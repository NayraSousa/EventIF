package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Inscritos e presença de uma atividade: RF08, tela 9.
 *
 * O dono (RS05) é conferido pelo AtividadeService, a partir do evento da atividade.
 * Evento ENCERRADO ou CANCELADO fica congelado: a lista abre só para leitura e a presença não muda
 * mais, porque o certificado (RN07) sai dela. E a presença só pode ser marcada a partir do início da
 * atividade: antes disso ninguém esteve lá. Como o participante só cancela a inscrição antes do início
 * (RN06), o cancelamento nunca apaga uma presença.
 */
@Service
public class PresencaService {

    static final String MSG_ANTES_DO_INICIO =
            "A presença só pode ser registrada a partir do início da atividade (%s).";
    static final String MSG_LEITURA_ENCERRADO = "Este evento está encerrado. A presença não pode mais ser alterada.";
    static final String MSG_LEITURA_CANCELADO = "Este evento foi cancelado. Não há presença para registrar.";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AtividadeService atividadeService;
    private final InscricaoRepository inscricaoRepository;

    public PresencaService(AtividadeService atividadeService, InscricaoRepository inscricaoRepository) {
        this.atividadeService = atividadeService;
        this.inscricaoRepository = inscricaoRepository;
    }

    /**
     * Tela 9: a atividade, os inscritos em ordem alfabética e, quando a presença não pode ser alterada,
     * o motivo (null = pode alterar).
     */
    public record InscritosDaAtividade(Atividade atividade, List<Inscricao> inscricoes, String bloqueio) {
        public boolean editavel() {
            return bloqueio == null;
        }
    }

    @Transactional(readOnly = true)
    public InscritosDaAtividade listarInscritos(Long atividadeId, String email) {
        Atividade atividade = atividadeService.buscarDoOrganizador(atividadeId, email);
        return new InscritosDaAtividade(atividade,
                inscricaoRepository.findByAtividadeIdOrderByUsuarioNomeAscIdAsc(atividadeId),
                bloqueio(atividade, LocalDateTime.now()));
    }

    private static String bloqueio(Atividade atividade, LocalDateTime agora) {
        StatusEvento status = atividade.getEvento().getStatus();
        if (status == StatusEvento.ENCERRADO) {
            return MSG_LEITURA_ENCERRADO;
        }
        if (status == StatusEvento.CANCELADO) {
            return MSG_LEITURA_CANCELADO;
        }
        if (agora.isBefore(atividade.getInicio())) {
            return MSG_ANTES_DO_INICIO.formatted(DATA_HORA.format(atividade.getInicio()));
        }
        return null;
    }

    /**
     * RF08: salva a presença em lote. Os inscritos marcados ficam presentes e os desmarcados, ausentes.
     *
     * Só as inscrições desta atividade são alteradas: um id de inscrição de outra atividade, forjado
     * no POST, é ignorado. Evento ENCERRADO ou CANCELADO lança BusinessException (via buscarParaEdicao),
     * e atividade que ainda não começou também.
     *
     * @return quantos inscritos ficaram presentes
     */
    @Transactional
    public long registrar(Long atividadeId, Collection<Long> inscricoesPresentes, String email) {
        Atividade atividade = atividadeService.buscarParaEdicao(atividadeId, email);
        if (LocalDateTime.now().isBefore(atividade.getInicio())) {
            throw new BusinessException(MSG_ANTES_DO_INICIO.formatted(DATA_HORA.format(atividade.getInicio())));
        }

        Set<Long> presentes = inscricoesPresentes == null ? Set.of() : Set.copyOf(inscricoesPresentes);
        long total = 0;
        for (Inscricao inscricao : inscricaoRepository.findByAtividadeIdOrderByUsuarioNomeAscIdAsc(atividadeId)) {
            boolean presente = presentes.contains(inscricao.getId());
            inscricao.setPresente(presente);   // entidade gerenciada: o UPDATE sai no fim da transação
            if (presente) {
                total++;
            }
        }
        return total;
    }
}
