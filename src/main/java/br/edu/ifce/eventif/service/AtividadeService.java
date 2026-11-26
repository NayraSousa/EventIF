package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadeForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AtividadeService {

    static final String MSG_FIM_ANTES_INICIO = "O fim da atividade deve ser posterior ao início.";
    static final String MSG_FORA_DO_PERIODO = "A atividade deve estar dentro do período do evento (%s a %s).";
    static final String MSG_VAGAS_MENOR_QUE_INSCRITOS = "As vagas não podem ser menores que o número de inscritos (%d).";
    static final String MSG_EXCLUIR_COM_INSCRICOES = "Não é possível excluir uma atividade com inscrições.";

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

        Atividade atividade = new Atividade(form.getTitulo().trim(), form.getMinistrante().trim(), form.getTipo(),
                form.getInicio(), form.getFim(), form.getVagas(), form.getCargaHoraria());
        atividade.setDescricao(vazioParaNull(form.getDescricao()));
        evento.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }

    @Transactional
    public Atividade atualizar(Long atividadeId, AtividadeForm form, String email) {
        Atividade atividade = buscarParaEdicao(atividadeId, email);
        validarDatas(form, atividade.getEvento());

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
        if (inscricaoRepository.countByAtividadeId(atividadeId) > 0) {
            throw new BusinessException(MSG_EXCLUIR_COM_INSCRICOES);
        }
        atividade.getEvento().removerAtividade(atividade);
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

    private static String vazioParaNull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
