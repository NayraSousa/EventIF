package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * EX04 (J8): testes de unidade do InscricaoService (serviço da Nayra) com JUnit e Mockito,
 * sem Spring e sem banco. Cobre RN03, RN04, RN05, RN06, RS06 e EX02.
 *
 * As datas são relativas a agora, porque o service compara com LocalDateTime.now().
 * A concorrência de verdade (duas pessoas na última vaga) fica no InscricaoConcorrenciaTests,
 * que precisa do banco para a trava funcionar.
 */
@ExtendWith(MockitoExtension.class)
class InscricaoServiceTests {

    private static final String LIA = "lia@teste.com";
    private static final Long ATIVIDADE_ID = 5L;
    private static final Long LIA_ID = 1L;

    @Mock private InscricaoRepository inscricaoRepository;
    @Mock private AtividadeRepository atividadeRepository;
    @Mock private EventoRepository eventoRepository;
    @Mock private UsuarioRepository usuarioRepository;

    @InjectMocks private InscricaoService inscricaoService;

    private Usuario lia;
    private Evento evento;
    private Atividade atividade;

    @BeforeEach
    void preparar() {
        lia = new Usuario("Lia", LIA, "hash");
        ReflectionTestUtils.setField(lia, "id", LIA_ID);
        lia.getPerfis().add(new Perfil(Perfil.PARTICIPANTE));

        LocalDateTime amanha = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0).withSecond(0).withNano(0);
        evento = new Evento("Semana", amanha.toLocalDate(), amanha.toLocalDate(),
                new Categoria("Semana"), new Usuario("Ana", "ana@teste.com", "hash"));
        evento.setStatus(StatusEvento.PUBLICADO);
        atividade = new Atividade("Oficina de Git", "Prof. X", TipoAtividade.OFICINA, amanha, amanha.plusHours(2), 2, 2);
        evento.adicionarAtividade(atividade);
        ReflectionTestUtils.setField(atividade, "id", ATIVIDADE_ID);
    }

    // ---------- RN05: vagas ----------

    @Test
    void rn05VagasEsgotadasLancaBusinessException() {
        travasDevolvemLiaEAAtividade();
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(LIA_ID, ATIVIDADE_ID)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(ATIVIDADE_ID)).thenReturn(2L);   // 2 vagas, 2 inscritos

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, ATIVIDADE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(InscricaoService.MSG_ESGOTADA);
        verify(inscricaoRepository, never()).saveAndFlush(any());
    }

    @Test
    void rn05UltimaVagaCriaAInscricao() {
        travasDevolvemLiaEAAtividade();
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(LIA_ID, ATIVIDADE_ID)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(ATIVIDADE_ID)).thenReturn(1L);
        when(inscricaoRepository.findAtividadesEmConflito(LIA_ID, atividade.getInicio(), atividade.getFim()))
                .thenReturn(List.of());
        when(inscricaoRepository.saveAndFlush(any())).thenAnswer(returnsFirstArg());

        Inscricao inscricao = inscricaoService.inscrever(LIA, ATIVIDADE_ID);

        assertThat(inscricao.getUsuario()).isSameAs(lia);
        assertThat(inscricao.getAtividade()).isSameAs(atividade);
        assertThat(inscricao.isPresente()).isFalse();
    }

    // ---------- Perfil conferido no banco ----------

    @Test
    void quemFoiPromovidoAOrganizadorComASessaoAbertaNaoSeInscreve() {
        lia.getPerfis().clear();
        lia.getPerfis().add(new Perfil(Perfil.ORGANIZADOR));
        when(usuarioRepository.buscarComTrava(LIA)).thenReturn(Optional.of(lia));

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, ATIVIDADE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(InscricaoService.MSG_NAO_PARTICIPANTE);
        verify(inscricaoRepository, never()).saveAndFlush(any());
    }

    // ---------- RN03 e RN04 ----------

    @Test
    void rn03EventoEmRascunhoLancaBusinessException() {
        evento.setStatus(StatusEvento.RASCUNHO);
        travasDevolvemLiaEAAtividade();

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, ATIVIDADE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(InscricaoService.MSG_EVENTO_FECHADO);
    }

    @Test
    void atividadeInexistenteLancaBusinessException() {
        when(usuarioRepository.buscarComTrava(LIA)).thenReturn(Optional.of(lia));
        when(atividadeRepository.buscarComTrava(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, 99L))
                .hasMessage(InscricaoService.MSG_ATIVIDADE_NAO_ENCONTRADA);
    }

    @Test
    void rn04InscricaoDuplicadaLancaBusinessException() {
        travasDevolvemLiaEAAtividade();
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(LIA_ID, ATIVIDADE_ID)).thenReturn(true);

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, ATIVIDADE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(InscricaoService.MSG_JA_INSCRITO);
        verify(inscricaoRepository, never()).saveAndFlush(any());
    }

    @Test
    void rn04DuploCliqueBarradoPelaRestricaoUnicaViraAMesmaMensagem() {
        travasDevolvemLiaEAAtividade();
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(LIA_ID, ATIVIDADE_ID)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(ATIVIDADE_ID)).thenReturn(0L);
        when(inscricaoRepository.findAtividadesEmConflito(LIA_ID, atividade.getInicio(), atividade.getFim()))
                .thenReturn(List.of());
        when(inscricaoRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uk_inscricao_usuario_atividade"));

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, ATIVIDADE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(InscricaoService.MSG_JA_INSCRITO);
    }

    // ---------- EX02: horário em conflito ----------

    @Test
    void ex02HorarioEmConflitoLancaBusinessExceptionComAAtividadeConflitante() {
        travasDevolvemLiaEAAtividade();
        when(inscricaoRepository.existsByUsuarioIdAndAtividadeId(LIA_ID, ATIVIDADE_ID)).thenReturn(false);
        when(inscricaoRepository.countByAtividadeId(ATIVIDADE_ID)).thenReturn(0L);
        Atividade outra = new Atividade("Minicurso de Spring", "Prof. Y", TipoAtividade.MINICURSO,
                atividade.getInicio().minusHours(1), atividade.getInicio().plusHours(1), 30, 2);
        when(inscricaoRepository.findAtividadesEmConflito(LIA_ID, atividade.getInicio(), atividade.getFim()))
                .thenReturn(List.of(outra));

        assertThatThrownBy(() -> inscricaoService.inscrever(LIA, ATIVIDADE_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Você já está inscrito em \"Minicurso de Spring\"")
                .hasMessageContaining("horário em conflito");
        verify(inscricaoRepository, never()).saveAndFlush(any());
    }

    // ---------- RN06 e RS06: cancelar ----------

    @Test
    void rn06CancelarDepoisDoInicioLancaBusinessException() {
        atividade.setInicio(LocalDateTime.now().minusMinutes(5));
        Inscricao inscricao = new Inscricao(lia, atividade);
        when(inscricaoRepository.findByIdAndUsuarioEmail(9L, LIA)).thenReturn(Optional.of(inscricao));

        assertThatThrownBy(() -> inscricaoService.cancelar(LIA, 9L))
                .isInstanceOf(BusinessException.class)
                .hasMessage(InscricaoService.MSG_JA_COMECOU_CANCELAR);
        verify(inscricaoRepository, never()).delete(any());
    }

    @Test
    void rn06CancelarAntesDoInicioApagaAInscricao() {
        Inscricao inscricao = new Inscricao(lia, atividade);
        when(inscricaoRepository.findByIdAndUsuarioEmail(9L, LIA)).thenReturn(Optional.of(inscricao));

        inscricaoService.cancelar(LIA, 9L);

        verify(inscricaoRepository).delete(inscricao);
    }

    @Test
    void cancelarEmEventoEncerradoLancaBusinessException() {
        evento.setStatus(StatusEvento.ENCERRADO);
        when(inscricaoRepository.findByIdAndUsuarioEmail(9L, LIA)).thenReturn(Optional.of(new Inscricao(lia, atividade)));

        assertThatThrownBy(() -> inscricaoService.cancelar(LIA, 9L))
                .hasMessage(InscricaoService.MSG_EVENTO_ENCERRADO_CANCELAR);
        verify(inscricaoRepository, never()).delete(any());
    }

    @Test
    void rs06InscricaoDeOutraPessoaLancaAccessDenied() {
        // A busca é por id E email da sessão: a inscrição de outra pessoa simplesmente não é encontrada.
        when(inscricaoRepository.findByIdAndUsuarioEmail(9L, LIA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> inscricaoService.cancelar(LIA, 9L))
                .isInstanceOf(AccessDeniedException.class);
        verify(inscricaoRepository, never()).delete(any());
    }

    // ---------- auxiliares ----------

    // As duas travas do inscrever (usuário e atividade, nessa ordem) devolvem a Lia e a oficina.
    private void travasDevolvemLiaEAAtividade() {
        when(usuarioRepository.buscarComTrava(LIA)).thenReturn(Optional.of(lia));
        when(atividadeRepository.buscarComTrava(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
    }
}
