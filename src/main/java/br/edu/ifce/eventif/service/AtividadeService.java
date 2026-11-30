package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadeForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AtividadeService {

    static final String MSG_FIM_ANTES_INICIO = "O fim da atividade deve ser posterior ao início.";
    static final String MSG_FORA_DO_PERIODO = "A atividade deve estar dentro do período do evento (%s a %s).";
    static final String MSG_VAGAS_MENOR_QUE_INSCRITOS = "As vagas não podem ser menores que o número de inscritos (%d).";
    static final String MSG_CARGA_MAIOR_QUE_DURACAO = "A carga horária não pode passar da duração da atividade (%s).";
    static final String MSG_EXCLUIR_COM_INSCRICOES = "Não é possível excluir uma atividade com inscrições.";
    static final String MSG_EXCLUIR_ULTIMA_PUBLICADO =
            "Um evento publicado precisa ter pelo menos uma atividade. Cadastre outra antes de excluir esta.";

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AtividadeRepository atividadeRepository;
    private final InscricaoRepository inscricaoRepository;
    private final EventoService eventoService;

    public AtividadeService(AtividadeRepository atividadeRepository,
                            InscricaoRepository inscricaoRepository,
                            EventoService eventoService) {
        this.atividadeRepository = atividadeRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.eventoService = eventoService;
    }

    @Transactional(readOnly = true)
    public Atividade buscarDoOrganizador(Long atividadeId, String email) {
        Atividade atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
        eventoService.buscarDoOrganizador(atividade.getEvento().getId(), email);
        return atividade;
    }

    @Transactional(readOnly = true)
    public Atividade buscarParaEdicao(Long atividadeId, String email) {
        Atividade atividade = buscarDoOrganizador(atividadeId, email);
        eventoService.buscarParaEdicao(atividade.getEvento().getId(), email);
        return atividade;
    }

    /** Tela 8: número de inscritos de cada atividade (id da atividade → inscritos), na mesma ordem. */
    @Transactional(readOnly = true)
    public Map<Long, Long> contarInscritos(List<Atividade> atividades) {
        Map<Long, Long> inscritos = new LinkedHashMap<>();
        for (Atividade atividade : atividades) {
            inscritos.put(atividade.getId(), inscricaoRepository.countByAtividadeId(atividade.getId()));
        }
        return inscritos;
    }

    @Transactional
    public Atividade criar(Long eventoId, AtividadeForm form, String email) {
        Evento evento = eventoService.buscarParaEdicao(eventoId, email);
        validarDatas(form, evento);
        validarCargaHoraria(form);

        Atividade atividade = new Atividade(form.getTitulo().trim(), form.getMinistrante().trim(), form.getTipo(),
                form.getInicio(), form.getFim(), form.getVagas(), form.getCargaHoraria());
        atividade.setDescricao(vazioParaNull(form.getDescricao()));
        evento.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }

    @Transactional
    public Atividade atualizar(Long atividadeId, AtividadeForm form, String email) {
        Atividade atividade = buscarParaEdicao(atividadeId, email);
        travar(atividadeId);
        validarDatas(form, atividade.getEvento());
        validarCargaHoraria(form);   // mudar o horário também pode deixar a carga acima da duração

        long inscritos = inscricaoRepository.countByAtividadeId(atividadeId);
        if (form.getVagas() < inscritos) {
            throw new BusinessException(MSG_VAGAS_MENOR_QUE_INSCRITOS.formatted(inscritos));
        }

        atividade.setTitulo(form.getTitulo().trim());
        atividade.setDescricao(vazioParaNull(form.getDescricao()));
        atividade.setMinistrante(form.getMinistrante().trim());
        atividade.setTipo(form.getTipo());
        atividade.setInicio(form.getInicio());
        atividade.setFim(form.getFim());
        atividade.setVagas(form.getVagas());
        atividade.setCargaHoraria(form.getCargaHoraria());
        return atividade;
    }

    @Transactional
    public void excluir(Long atividadeId, String email) {
        Atividade atividade = buscarParaEdicao(atividadeId, email);
        travar(atividadeId);
        if (inscricaoRepository.countByAtividadeId(atividadeId) > 0) {
            throw new BusinessException(MSG_EXCLUIR_COM_INSCRICOES);
        }
        // Mesma regra do EventoService.publicar: evento publicado sem atividade aparece na home
        // sem nada em que se inscrever. Em RASCUNHO pode ficar vazio, porque não é público.
        Evento evento = atividade.getEvento();
        if (evento.getStatus() == StatusEvento.PUBLICADO && evento.getAtividades().size() == 1) {
            throw new BusinessException(MSG_EXCLUIR_ULTIMA_PUBLICADO);
        }
        evento.removerAtividade(atividade);
    }

    /**
     * Trava a linha da atividade (SELECT ... FOR UPDATE) até o fim da transação, com a mesma trava
     * que o InscricaoService.inscrever usa. Assim a contagem de inscritos que vem logo depois não
     * fica velha: uma inscrição em andamento termina antes, ou espera esta transação acabar.
     * Sem isso, excluir enquanto alguém se inscreve dava erro 500 (chave estrangeira) e reduzir
     * as vagas podia deixar mais inscritos que vagas.
     */
    private void travar(Long atividadeId) {
        atividadeRepository.buscarComTrava(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
    }

    private void validarDatas(AtividadeForm form, Evento evento) {
        if (!form.getFim().isAfter(form.getInicio())) {
            throw new BusinessException(MSG_FIM_ANTES_INICIO);
        }
        boolean comecaAntes = form.getInicio().toLocalDate().isBefore(evento.getDataInicio());
        boolean terminaDepois = form.getFim().toLocalDate().isAfter(evento.getDataFim());
        if (comecaAntes || terminaDepois) {
            throw new BusinessException(MSG_FORA_DO_PERIODO.formatted(
                    evento.getDataInicio().format(DATA), evento.getDataFim().format(DATA)));
        }
    }

    /**
     * A carga horária vai para o certificado (RN07), então não pode passar da duração da atividade:
     * o certificado nunca mostra mais horas do que a atividade durou. Pode ser menor (intervalos).
     * A carga é em horas inteiras, por isso o limite é a duração arredondada para cima: uma palestra
     * de 30 min aceita 1 h, e uma atividade de 1h30 aceita até 2 h.
     */
    private void validarCargaHoraria(AtividadeForm form) {
        long minutos = Duration.between(form.getInicio(), form.getFim()).toMinutes();
        long limite = (minutos + 59) / 60;
        if (form.getCargaHoraria() > limite) {
            throw new BusinessException(MSG_CARGA_MAIOR_QUE_DURACAO.formatted(duracao(minutos)));
        }
    }

    // "30 min", "1h", "1h30", "26h".
    private static String duracao(long minutos) {
        long horas = minutos / 60;
        long resto = minutos % 60;
        if (horas == 0) {
            return resto + " min";
        }
        return resto == 0 ? horas + "h" : horas + "h" + String.format("%02d", resto);
    }

    private static String vazioParaNull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
