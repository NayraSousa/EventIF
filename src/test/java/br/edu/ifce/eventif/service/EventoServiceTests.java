package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.EventoForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * EX04 (J8): testes de unidade do EventoService com JUnit e Mockito, sem Spring e sem banco.
 * Os repositories são mocks; cada teste diz o que eles devolvem e confere a regra do service.
 *
 * Cobre RN02 (datas do evento), RS05 (dono do evento) e as regras auxiliares de publicar e encerrar,
 * com as mensagens da seção 9 do DIVISAO.md.
 */
@ExtendWith(MockitoExtension.class)
class EventoServiceTests {

    private static final String ANA = "ana@teste.com";
    private static final LocalDate DIA_10 = LocalDate.of(2026, 12, 10);
    private static final LocalDate DIA_12 = LocalDate.of(2026, 12, 12);

    @Mock private EventoRepository eventoRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private UsuarioRepository usuarioRepository;

    @InjectMocks private EventoService eventoService;

    private Usuario ana;
    private Categoria categoria;

    @BeforeEach
    void preparar() {
        ana = new Usuario("Ana", ANA, "hash");
        ana.getPerfis().add(new Perfil(Perfil.ORGANIZADOR));
        categoria = new Categoria("Congresso");
        ReflectionTestUtils.setField(categoria, "id", 1L);
    }

    // ---------- RN02 (evento) ----------

    @Test
    void rn02DataFimAnteriorAoInicioLancaBusinessException() {
        EventoForm form = form(DIA_12, DIA_10);

        assertThatThrownBy(() -> eventoService.criar(form, ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(EventoService.MSG_DATAS);
        verify(eventoRepository, never()).save(any());
    }

    @Test
    void rn02EventoDeUmDiaEAceitoENasceEmRascunhoComOrganizadorDaSessao() {
        when(usuarioRepository.buscarComTrava(ANA)).thenReturn(Optional.of(ana));
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(categoria));
        when(eventoRepository.save(any())).thenAnswer(returnsFirstArg());

        Evento criado = eventoService.criar(form(DIA_10, DIA_10), ANA);

        assertThat(criado.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
        assertThat(criado.getOrganizador()).isSameAs(ana);
        assertThat(criado.getTitulo()).isEqualTo("Semana de Redes");   // sem os espaços das pontas
        assertThat(criado.getDataFim()).isEqualTo(criado.getDataInicio());
    }

    @Test
    void rn02EncolherOPeriodoDeixandoAtividadeForaLancaBusinessException() {
        Evento evento = eventoDaAna(10L, StatusEvento.RASCUNHO);
        evento.adicionarAtividade(atividadeNoDia(DIA_12));
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(evento));

        assertThatThrownBy(() -> eventoService.atualizar(10L, form(DIA_10, DIA_12.minusDays(1)), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(EventoService.MSG_ATIVIDADES_FORA);
        assertThat(evento.getDataFim()).isEqualTo(DIA_12);   // nada mudou
    }

    // ---------- RS05 ----------

    @Test
    void rs05EventoDeOutroOrganizadorLancaAccessDenied() {
        Evento doBeto = new Evento("Evento do Beto", DIA_10, DIA_12, categoria, new Usuario("Beto", "beto@teste.com", "hash"));
        when(eventoRepository.findById(20L)).thenReturn(Optional.of(doBeto));

        assertThatThrownBy(() -> eventoService.buscarDoOrganizador(20L, ANA))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rs05EventoInexistenteLancaRecursoNaoEncontrado() {
        when(eventoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventoService.buscarDoOrganizador(99L, ANA))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- RF06: publicar e encerrar ----------

    @Test
    void publicarSemAtividadeLancaBusinessException() {
        Evento evento = eventoDaAna(10L, StatusEvento.RASCUNHO);
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(evento));

        assertThatThrownBy(() -> eventoService.publicar(10L, ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(EventoService.MSG_PUBLICAR_SEM_ATIVIDADE);
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
    }

    @Test
    void publicarComAtividadeMudaParaPublicado() {
        Evento evento = eventoDaAna(10L, StatusEvento.RASCUNHO);
        evento.adicionarAtividade(atividadeNoDia(DIA_10));
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(evento));

        eventoService.publicar(10L, ANA);

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.PUBLICADO);
    }

    @Test
    void encerrarEventoEmRascunhoLancaBusinessException() {
        Evento evento = eventoDaAna(10L, StatusEvento.RASCUNHO);
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(evento));

        assertThatThrownBy(() -> eventoService.encerrar(10L, ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(EventoService.MSG_ENCERRAR);
    }

    @Test
    void editarEventoEncerradoLancaBusinessException() {
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(eventoDaAna(10L, StatusEvento.ENCERRADO)));

        assertThatThrownBy(() -> eventoService.atualizar(10L, form(DIA_10, DIA_12), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(EventoService.MSG_EDITAR_ENCERRADO);
    }

    // ---------- auxiliares ----------

    private static EventoForm form(LocalDate inicio, LocalDate fim) {
        EventoForm form = new EventoForm();
        form.setTitulo("  Semana de Redes  ");
        form.setDataInicio(inicio);
        form.setDataFim(fim);
        form.setCategoriaId(1L);
        return form;
    }

    private Evento eventoDaAna(Long id, StatusEvento status) {
        Evento evento = new Evento("Evento da Ana", DIA_10, DIA_12, categoria, ana);
        evento.setStatus(status);
        ReflectionTestUtils.setField(evento, "id", id);
        return evento;
    }

    private static Atividade atividadeNoDia(LocalDate dia) {
        return new Atividade("Palestra", "Prof. X", TipoAtividade.PALESTRA,
                LocalDateTime.of(dia.getYear(), dia.getMonth(), dia.getDayOfMonth(), 9, 0),
                LocalDateTime.of(dia.getYear(), dia.getMonth(), dia.getDayOfMonth(), 10, 0), 30, 1);
    }
}
