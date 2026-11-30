package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadeDetalhe;
import br.edu.ifce.eventif.dto.DetalheEvento;
import br.edu.ifce.eventif.dto.MinhaInscricao;
import br.edu.ifce.eventif.dto.MinhaInscricao.Presenca;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Inscrições (RF10 a RF13, RN03 a RN06, RS06).
 *
 * Em todo método, o email vem da sessão (principal.getName() no controller), nunca de um campo
 * de formulário. É isso que impede uma pessoa de agir em nome de outra (RS06).
 */
@Service
public class InscricaoService {

    // Mensagens da seção 9 do DIVISAO.md (package-private para os testes conferirem o texto exato).
    static final String MSG_ATIVIDADE_NAO_ENCONTRADA = "Atividade não encontrada.";
    static final String MSG_EVENTO_FECHADO = "Este evento não está aberto para inscrições.";
    static final String MSG_JA_INSCRITO = "Você já está inscrito nesta atividade.";
    static final String MSG_ESGOTADA = "Vagas esgotadas para esta atividade.";
    static final String MSG_JA_COMECOU_INSCREVER = "Esta atividade já começou; as inscrições estão encerradas.";
    static final String MSG_JA_COMECOU_CANCELAR = "Não é possível cancelar: a atividade já começou.";
    static final String MSG_EVENTO_ENCERRADO_CANCELAR = "Não é possível cancelar: o evento já foi encerrado.";
    static final String MSG_EVENTO_CANCELADO_CANCELAR = "Esta inscrição não pode ser cancelada: o evento foi cancelado.";
    static final String MSG_CONFLITO =
            "Você já está inscrito em \"%s\" (%s), que tem horário em conflito com esta atividade.";

    static final String MSG_NAO_PARTICIPANTE =
            "Só participantes podem se inscrever. Se o seu perfil mudou, saia e entre de novo.";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final InscricaoRepository inscricaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;

    public InscricaoService(InscricaoRepository inscricaoRepository,
                            AtividadeRepository atividadeRepository,
                            EventoRepository eventoRepository,
                            UsuarioRepository usuarioRepository) {
        this.inscricaoRepository = inscricaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.eventoRepository = eventoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // ---------- RF10: detalhes do evento (tela 2) ----------

    /**
     * Página pública do evento. Só evento PUBLICADO: rascunho e encerrado dão 404, igual a um id
     * que não existe (a página não revela que o evento existe).
     *
     * @param email usuário logado, ou null para visitante (aí ninguém aparece como inscrito)
     */
    @Transactional(readOnly = true)
    public DetalheEvento detalharEvento(Long eventoId, String email) {
        Evento evento = eventoRepository.findById(eventoId)
                .filter(e -> e.getStatus() == StatusEvento.PUBLICADO)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));

        LocalDateTime agora = LocalDateTime.now();

        // Em quais atividades deste evento a pessoa já está inscrita ("Você está inscrito").
        Set<Long> inscritoEm = email == null ? Set.of()
                : inscricaoRepository.findByUsuarioEmailAndAtividadeEventoId(email, eventoId).stream()
                        .map(i -> i.getAtividade().getId())
                        .collect(Collectors.toSet());

        // EX02: inscrições da pessoa que ainda podem conflitar (evento publicado, atividade não terminada).
        List<Atividade> minhas = email == null ? List.of()
                : inscricaoRepository.findAtividadesQuePodemConflitar(email, agora);

        List<AtividadeDetalhe> atividades = evento.getAtividades().stream()   // já em ordem de início
                .map(a -> new AtividadeDetalhe(
                        a,
                        vagasRestantes(a),
                        inscritoEm.contains(a.getId()),
                        !agora.isBefore(a.getInicio()),
                        minhas.stream()
                                .filter(m -> !m.getId().equals(a.getId()) && horariosCruzam(m, a))
                                .map(Atividade::getTitulo)
                                .findFirst().orElse(null)))
                .toList();

        // Categoria é LAZY: inicializa aqui, dentro da transação, para o template mostrar o nome.
        evento.getCategoria().getNome();
        return new DetalheEvento(evento, atividades);
    }

    // ---------- RF11: inscrever ----------

    /**
     * RF11. As regras são conferidas nesta ordem, e a primeira que falhar define a mensagem:
     * atividade existe, RN03 (evento publicado), atividade ainda não começou, RN04 (duplicada),
     * RN05 (vagas) e EX02 (conflito de horário com outra inscrição da pessoa).
     *
     * Ordem das travas: primeiro o usuário, depois a atividade. Toda inscrição segue esta ordem,
     * então duas transações nunca ficam esperando uma pela outra em círculo (deadlock).
     */
    @Transactional
    public Inscricao inscrever(String email, Long atividadeId) {
        // EX02: trava a linha do usuário (ver UsuarioRepository.buscarComTrava).
        Usuario usuario = usuarioRepository.buscarComTrava(email)
                .orElseThrow(() -> new IllegalStateException("Usuário logado não existe: " + email));

        // O perfil da sessão só muda no próximo login. Quem foi promovido a organizador com a sessão
        // aberta ainda passa pelo SecurityConfig, então o perfil é conferido aqui, no banco. Com a
        // trava acima, isto também fecha a corrida com UsuarioService.concederOrganizador.
        if (usuario.getPerfis().stream().noneMatch(p -> p.getNome().equals(Perfil.PARTICIPANTE))) {
            throw new BusinessException(MSG_NAO_PARTICIPANTE);
        }

        // RN05: a trava vale até o fim desta transação (ver AtividadeRepository.buscarComTrava).
        Atividade atividade = atividadeRepository.buscarComTrava(atividadeId)
                .orElseThrow(() -> new BusinessException(MSG_ATIVIDADE_NAO_ENCONTRADA));

        // RN03: o botão só aparece em evento publicado, mas um POST forjado chega aqui com qualquer id.
        if (atividade.getEvento().getStatus() != StatusEvento.PUBLICADO) {
            throw new BusinessException(MSG_EVENTO_FECHADO);
        }

        // Regra auxiliar: não faz sentido entrar numa atividade que já começou (e, pela RN06,
        // a pessoa nem conseguiria cancelar depois).
        if (!LocalDateTime.now().isBefore(atividade.getInicio())) {
            throw new BusinessException(MSG_JA_COMECOU_INSCREVER);
        }

        // RN04, caso comum.
        if (inscricaoRepository.existsByUsuarioIdAndAtividadeId(usuario.getId(), atividadeId)) {
            throw new BusinessException(MSG_JA_INSCRITO);
        }

        // RN05.
        if (vagasRestantes(atividade) <= 0) {
            throw new BusinessException(MSG_ESGOTADA);
        }

        // EX02: a pessoa não pode estar em dois lugares ao mesmo tempo, nem em eventos diferentes.
        inscricaoRepository.findAtividadesEmConflito(usuario.getId(), atividade.getInicio(), atividade.getFim())
                .stream().findFirst()
                .ifPresent(conflito -> {
                    throw new BusinessException(MSG_CONFLITO.formatted(conflito.getTitulo(), horario(conflito)));
                });

        try {
            // saveAndFlush manda o INSERT agora, para a restrição única do banco falhar aqui dentro.
            return inscricaoRepository.saveAndFlush(new Inscricao(usuario, atividade));
        } catch (DataIntegrityViolationException e) {
            // RN04, caso raro: duplo clique. A restrição uk_inscricao_usuario_atividade barra a segunda.
            throw new BusinessException(MSG_JA_INSCRITO);
        }
    }

    /**
     * Para onde voltar depois de uma tentativa de inscrição: a página do evento da atividade.
     * Vazio se a atividade não existe ou se o evento não está PUBLICADO, porque aí a página do
     * evento dá 404 e a mensagem se perderia (o controller volta para a home, onde ela aparece).
     */
    @Transactional(readOnly = true)
    public Optional<Long> buscarEventoDaAtividade(Long atividadeId) {
        return atividadeRepository.findById(atividadeId)
                .map(Atividade::getEvento)
                .filter(e -> e.getStatus() == StatusEvento.PUBLICADO)
                .map(Evento::getId);
    }

    // ---------- RF12: cancelar ----------

    /**
     * RF12. RS06: a inscrição é buscada pelo id E pelo email da sessão. Inscrição de outra pessoa e
     * id inexistente dão o mesmo 403 (decisão 4 da seção 9), sem revelar se o id existe.
     * Cancelar apaga o registro (decisão 2): a vaga volta e a pessoa pode se inscrever de novo.
     */
    @Transactional
    public void cancelar(String email, Long inscricaoId) {
        Inscricao inscricao = inscricaoRepository.findByIdAndUsuarioEmail(inscricaoId, email)
                .orElseThrow(() -> new AccessDeniedException("Esta inscrição não é sua."));

        // Evento encerrado fica congelado: a inscrição guarda a presença, e o certificado (RN07) sai dela.
        // Evento cancelado também: a inscrição fica no histórico como "Evento cancelado".
        StatusEvento status = inscricao.getAtividade().getEvento().getStatus();
        if (status == StatusEvento.CANCELADO) {
            throw new BusinessException(MSG_EVENTO_CANCELADO_CANCELAR);
        }
        if (status != StatusEvento.PUBLICADO) {
            throw new BusinessException(MSG_EVENTO_ENCERRADO_CANCELAR);
        }

        // RN06: só antes do início. No horário exato do início já não pode.
        if (!LocalDateTime.now().isBefore(inscricao.getAtividade().getInicio())) {
            throw new BusinessException(MSG_JA_COMECOU_CANCELAR);
        }
        inscricaoRepository.delete(inscricao);
    }

    // ---------- RF13: minhas inscrições (tela 4) ----------

    /** Só as inscrições do usuário logado (RS06), em ordem de início da atividade. */
    @Transactional(readOnly = true)
    public List<MinhaInscricao> listarDoUsuario(String email) {
        LocalDateTime agora = LocalDateTime.now();
        return inscricaoRepository.findByUsuarioEmailOrderByAtividadeInicioAscIdAsc(email).stream()
                .map(i -> paraLinha(i, agora))
                .toList();
    }

    private MinhaInscricao paraLinha(Inscricao inscricao, LocalDateTime agora) {
        Atividade atividade = inscricao.getAtividade();
        Evento evento = atividade.getEvento();
        boolean publicado = evento.getStatus() == StatusEvento.PUBLICADO;
        boolean encerrado = evento.getStatus() == StatusEvento.ENCERRADO;

        Presenca presenca = evento.getStatus() == StatusEvento.CANCELADO ? Presenca.EVENTO_CANCELADO
                : inscricao.isPresente() ? Presenca.SIM
                : encerrado ? Presenca.NAO
                : Presenca.AGUARDANDO;

        return new MinhaInscricao(
                inscricao.getId(),
                evento.getId(),
                evento.getTitulo(),
                publicado,
                atividade.getTitulo(),
                atividade.getInicio(),
                atividade.getFim(),
                presenca,
                publicado && agora.isBefore(atividade.getInicio()),   // mesmas regras do cancelar()
                encerrado && inscricao.isPresente());    // RN07 é conferida de novo pela Julia (J6)
    }

    // EX02: mesma regra da consulta InscricaoRepository.findAtividadesEmConflito, usada na tela de detalhes.
    private static boolean horariosCruzam(Atividade a, Atividade b) {
        return a.getInicio().isBefore(b.getFim()) && a.getFim().isAfter(b.getInicio());
    }

    // "10/12/2026 14:00 às 16:00"; se terminar em outro dia, "10/12/2026 14:00 às 11/12/2026 16:00".
    private static String horario(Atividade atividade) {
        boolean mesmoDia = atividade.getInicio().toLocalDate().equals(atividade.getFim().toLocalDate());
        return DATA_HORA.format(atividade.getInicio()) + " às "
                + (mesmoDia ? HORA : DATA_HORA).format(atividade.getFim());
    }

    // Decisão 5 da seção 9: vagas restantes = vagas − inscrições. Sem lista de espera.
    private long vagasRestantes(Atividade atividade) {
        return atividade.getVagas() - inscricaoRepository.countByAtividadeId(atividade.getId());
    }
}
