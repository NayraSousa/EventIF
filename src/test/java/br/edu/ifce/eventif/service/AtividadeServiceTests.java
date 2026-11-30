package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.AtividadeForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
 * EX04 (J8): testes de unidade do AtividadeService com JUnit e Mockito, sem Spring e sem banco.
 *
 * O EventoService também é mock: o "dono do evento" (RS05) e o "evento encerrado" já são testados
 * nos testes dele. Aqui ficam RN02 (atividade) e as regras de vagas x inscritos.
 * O evento de todos os testes vai de 10 a 12/12/2026.
 */
@ExtendWith(MockitoExtension.class)
class AtividadeServiceTests {

    private static final String ANA = "ana@teste.com";

    @Mock private AtividadeRepository atividadeRepository;
    @Mock private InscricaoRepository inscricaoRepository;
    @Mock private EventoService eventoService;

    @InjectMocks private AtividadeService atividadeService;

    private Evento evento;

    @BeforeEach
    void preparar() {
        evento = new Evento("Congresso", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                new Categoria("Congresso"), new Usuario("Ana", ANA, "hash"));
        ReflectionTestUtils.setField(evento, "id", 10L);
    }

    // ---------- RN02 (atividade) ----------

    @Test
    void rn02FimIgualAoInicioLancaBusinessException() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);

        assertThatThrownBy(() -> atividadeService.criar(10L, form(hora(10, 9), hora(10, 9), 30), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AtividadeService.MSG_FIM_ANTES_INICIO);
        verify(atividadeRepository, never()).save(any());
    }

    @Test
    void rn02AtividadeQueComecaAntesDoEventoLancaBusinessException() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);

        assertThatThrownBy(() -> atividadeService.criar(10L, form(hora(9, 23), hora(10, 1), 30), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage("A atividade deve estar dentro do período do evento (10/12/2026 a 12/12/2026).");
        assertThat(evento.getAtividades()).isEmpty();
    }

    @Test
    void rn02AtividadeQueTerminaDepoisDoEventoLancaBusinessException() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);

        assertThatThrownBy(() -> atividadeService.criar(10L, form(hora(12, 23), hora(13, 1), 30), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessageStartingWith("A atividade deve estar dentro do período do evento");
    }

    @Test
    void rn02AtividadeNoPrimeiroENoUltimoDiaEAceita() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);
        when(atividadeRepository.save(any())).thenAnswer(returnsFirstArg());

        atividadeService.criar(10L, form(hora(10, 0), hora(10, 1), 30), ANA);
        atividadeService.criar(10L, form(hora(12, 22), LocalDateTime.of(2026, 12, 12, 23, 59), 30), ANA);

        assertThat(evento.getAtividades()).hasSize(2)
                .allSatisfy(a -> assertThat(a.getEvento()).isSameAs(evento));
    }

    @Test
    void criarUsaABuscaDoEventoServiceQueRecusaEventoEncerrado() {
        when(eventoService.buscarParaEdicao(10L, ANA))
                .thenThrow(new BusinessException("Não é possível editar um evento encerrado."));

        assertThatThrownBy(() -> atividadeService.criar(10L, form(hora(10, 9), hora(10, 10), 30), ANA))
                .hasMessage("Não é possível editar um evento encerrado.");
        verify(atividadeRepository, never()).save(any());
    }

    // ---------- Carga horária: no máximo a duração da atividade ----------

    @Test
    void cargaHorariaMaiorQueADuracaoLancaBusinessException() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);

        assertThatThrownBy(() -> atividadeService.criar(10L, form(hora(10, 9), hora(10, 10), 30, 40), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage("A carga horária não pode passar da duração da atividade (1h).");
        verify(atividadeRepository, never()).save(any());
    }

    @Test
    void duracaoQuebradaArredondaParaCima() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);
        when(atividadeRepository.save(any())).thenAnswer(returnsFirstArg());

        // 30 min aceita 1 h; 1h30 aceita 2 h, mas não 3.
        atividadeService.criar(10L, form(hora(10, 9), hora(10, 9).plusMinutes(30), 30, 1), ANA);
        atividadeService.criar(10L, form(hora(10, 14), hora(10, 14).plusMinutes(90), 30, 2), ANA);
        assertThatThrownBy(() -> atividadeService.criar(10L, form(hora(10, 16), hora(10, 16).plusMinutes(90), 30, 3), ANA))
                .hasMessage("A carga horária não pode passar da duração da atividade (1h30).");

        assertThat(evento.getAtividades()).hasSize(2);
    }

    @Test
    void cargaMenorQueADuracaoEAceita() {
        when(eventoService.buscarParaEdicao(10L, ANA)).thenReturn(evento);
        when(atividadeRepository.save(any())).thenAnswer(returnsFirstArg());

        // Das 8:00 às 17:00 com almoço: 9 h de duração, 8 h certificadas.
        Atividade criada = atividadeService.criar(10L, form(hora(10, 8), hora(10, 17), 30, 8), ANA);

        assertThat(criada.getCargaHoraria()).isEqualTo(8);
    }

    @Test
    void encurtarOHorarioNaoPodeDeixarACargaAcimaDaDuracao() {
        Atividade atividade = atividadeSalva(5L, 30);

        assertThatThrownBy(() -> atividadeService.atualizar(5L, form(hora(10, 9), hora(10, 9).plusMinutes(45), 30, 2), ANA))
                .hasMessage("A carga horária não pode passar da duração da atividade (45 min).");
        assertThat(atividade.getFim()).isEqualTo(hora(10, 10));
    }

    // ---------- Regras auxiliares: vagas x inscritos ----------

    @Test
    void naoReduzVagasAbaixoDoNumeroDeInscritos() {
        Atividade atividade = atividadeSalva(5L, 30);
        when(inscricaoRepository.countByAtividadeId(5L)).thenReturn(3L);

        assertThatThrownBy(() -> atividadeService.atualizar(5L, form(hora(10, 9), hora(10, 10), 2), ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage("As vagas não podem ser menores que o número de inscritos (3).");
        assertThat(atividade.getVagas()).isEqualTo(30);
    }

    @Test
    void vagasIguaisAoNumeroDeInscritosSaoAceitas() {
        Atividade atividade = atividadeSalva(5L, 30);
        when(inscricaoRepository.countByAtividadeId(5L)).thenReturn(3L);

        atividadeService.atualizar(5L, form(hora(10, 9), hora(10, 10), 3), ANA);

        assertThat(atividade.getVagas()).isEqualTo(3);
    }

    @Test
    void naoExcluiAtividadeComInscricoes() {
        Atividade atividade = atividadeSalva(5L, 30);
        when(inscricaoRepository.countByAtividadeId(5L)).thenReturn(1L);

        assertThatThrownBy(() -> atividadeService.excluir(5L, ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AtividadeService.MSG_EXCLUIR_COM_INSCRICOES);
        assertThat(evento.getAtividades()).containsExactly(atividade);
    }

    @Test
    void excluiAtividadeSemInscricoesETravaAntesDeContar() {
        Atividade atividade = atividadeSalva(5L, 30);
        when(inscricaoRepository.countByAtividadeId(5L)).thenReturn(0L);

        atividadeService.excluir(5L, ANA);

        assertThat(evento.getAtividades()).doesNotContain(atividade);
        verify(atividadeRepository).buscarComTrava(5L);   // a trava da correção da J4
    }

    @Test
    void naoExcluiAUltimaAtividadeDeEventoPublicado() {
        evento.setStatus(StatusEvento.PUBLICADO);
        Atividade atividade = atividadeSalva(5L, 30);
        when(inscricaoRepository.countByAtividadeId(5L)).thenReturn(0L);

        assertThatThrownBy(() -> atividadeService.excluir(5L, ANA))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AtividadeService.MSG_EXCLUIR_ULTIMA_PUBLICADO);
        assertThat(evento.getAtividades()).containsExactly(atividade);
    }

    // ---------- auxiliares ----------

    // Atividade já gravada no evento, com o que atualizar/excluir buscam no repository.
    private Atividade atividadeSalva(Long id, int vagas) {
        Atividade atividade = new Atividade("Palestra", "Prof. X", TipoAtividade.PALESTRA,
                hora(10, 9), hora(10, 10), vagas, 1);
        evento.adicionarAtividade(atividade);
        ReflectionTestUtils.setField(atividade, "id", id);
        when(atividadeRepository.findById(id)).thenReturn(Optional.of(atividade));
        when(atividadeRepository.buscarComTrava(id)).thenReturn(Optional.of(atividade));
        return atividade;
    }

    private static AtividadeForm form(LocalDateTime inicio, LocalDateTime fim, int vagas, int cargaHoraria) {
        AtividadeForm form = form(inicio, fim, vagas);
        form.setCargaHoraria(cargaHoraria);
        return form;
    }

    private static AtividadeForm form(LocalDateTime inicio, LocalDateTime fim, int vagas) {
        AtividadeForm form = new AtividadeForm();
        form.setTitulo("Palestra");
        form.setMinistrante("Prof. X");
        form.setTipo(TipoAtividade.PALESTRA);
        form.setInicio(inicio);
        form.setFim(fim);
        form.setVagas(vagas);
        form.setCargaHoraria(1);
        return form;
    }

    private static LocalDateTime hora(int diaDeDezembro, int hora) {
        return LocalDateTime.of(2026, 12, diaDeDezembro, hora, 0);
    }
}
