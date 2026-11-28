package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.Certificado;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Certificado de participação: RF14, RN07, tela 5.
 *
 * O email vem da sessão (principal.getName() no controller), nunca da URL: cada pessoa só gera
 * o próprio certificado. A URL só diz o evento.
 */
@Service
public class CertificadoService {

    // Mensagens da seção 9 do DIVISAO.md (package-private para os testes conferirem o texto exato).
    static final String MSG_NAO_ENCERRADO = "O certificado só fica disponível após o encerramento do evento.";
    static final String MSG_SEM_PRESENCA = "Você não tem presença registrada neste evento.";

    private final EventoRepository eventoRepository;
    private final InscricaoRepository inscricaoRepository;

    public CertificadoService(EventoRepository eventoRepository, InscricaoRepository inscricaoRepository) {
        this.eventoRepository = eventoRepository;
        this.inscricaoRepository = inscricaoRepository;
    }

    /**
     * RN07: o evento precisa estar ENCERRADO e o usuário precisa ter presença em pelo menos uma
     * atividade dele. eventoId inexistente dá 404.
     */
    @Transactional(readOnly = true)
    public Certificado gerar(String email, Long eventoId) {
        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        if (evento.getStatus() != StatusEvento.ENCERRADO) {
            throw new BusinessException(MSG_NAO_ENCERRADO);
        }

        List<Inscricao> presencas = inscricaoRepository
                .findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrueOrderByAtividadeInicioAsc(eventoId, email);
        if (presencas.isEmpty()) {
            // Inclui quem nem se inscreveu no evento.
            throw new BusinessException(MSG_SEM_PRESENCA);
        }

        List<Certificado.Item> atividades = presencas.stream()
                .map(Inscricao::getAtividade)
                .map(CertificadoService::paraItem)
                .toList();
        int totalHoras = atividades.stream().mapToInt(Certificado.Item::cargaHoraria).sum();

        return new Certificado(
                presencas.getFirst().getUsuario().getNome(),
                evento.getTitulo(),
                evento.getLocal(),
                evento.getDataInicio(),
                evento.getDataFim(),
                evento.getOrganizador().getNome(),
                atividades,
                totalHoras,
                LocalDate.now());
    }

    private static Certificado.Item paraItem(Atividade atividade) {
        return new Certificado.Item(atividade.getTitulo(), atividade.getTipo().getDescricao(),
                atividade.getMinistrante(), atividade.getInicio(), atividade.getCargaHoraria());
    }
}
