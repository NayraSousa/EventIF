package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Inscritos e presença de uma atividade: RF08, tela 9.
 *
 * O dono (RS05) é conferido pelo AtividadeService, a partir do evento da atividade.
 * Evento ENCERRADO fica congelado: a lista abre só para leitura e a presença não muda mais,
 * porque o certificado (RN07) sai dela.
 */
@Service
public class PresencaService {

    private final AtividadeService atividadeService;
    private final InscricaoRepository inscricaoRepository;

    public PresencaService(AtividadeService atividadeService, InscricaoRepository inscricaoRepository) {
        this.atividadeService = atividadeService;
        this.inscricaoRepository = inscricaoRepository;
    }

    /** Tela 9: a atividade, os inscritos em ordem alfabética e se a presença ainda pode ser alterada. */
    public record InscritosDaAtividade(Atividade atividade, List<Inscricao> inscricoes, boolean editavel) {
    }

    @Transactional(readOnly = true)
    public InscritosDaAtividade listarInscritos(Long atividadeId, String email) {
        Atividade atividade = atividadeService.buscarDoOrganizador(atividadeId, email);
        boolean editavel = atividade.getEvento().getStatus() != StatusEvento.ENCERRADO;
        return new InscritosDaAtividade(atividade,
                inscricaoRepository.findByAtividadeIdOrderByUsuarioNomeAscIdAsc(atividadeId), editavel);
    }

    /**
     * RF08: salva a presença em lote. Os inscritos marcados ficam presentes e os desmarcados, ausentes.
     *
     * Só as inscrições desta atividade são alteradas: um id de inscrição de outra atividade, forjado
     * no POST, é ignorado. Evento ENCERRADO lança BusinessException (via buscarParaEdicao).
     *
     * @return quantos inscritos ficaram presentes
     */
    @Transactional
    public long registrar(Long atividadeId, Collection<Long> inscricoesPresentes, String email) {
        atividadeService.buscarParaEdicao(atividadeId, email);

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
