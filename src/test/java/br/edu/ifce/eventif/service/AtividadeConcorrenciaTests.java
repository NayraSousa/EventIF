package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.config.SeedUsuarios;
import br.edu.ifce.eventif.dto.AtividadeForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A brecha da J4: o organizador exclui a atividade ou reduz as vagas enquanto alguém se inscreve.
 *
 * Uma thread faz o papel da inscrição em andamento: trava a atividade (a mesma trava do
 * InscricaoService.inscrever), espera um pouco e só então grava a inscrição. Enquanto isso, o
 * organizador tenta excluir ou editar. Com a trava no AtividadeService, ele espera a inscrição
 * terminar e já conta o inscrito novo. Sem ela, o excluir dava erro 500 (chave estrangeira).
 *
 * Sem @Transactional de propósito: cada thread precisa da sua própria transação, como duas
 * requisições de verdade. Por isso os dados são apagados no @AfterEach.
 */
@SpringBootTest
class AtividadeConcorrenciaTests {

    private static final String ORGANIZADOR = SeedUsuarios.EMAIL_ORGANIZADOR;
    // Tempo em que a "inscrição" segura a trava antes de gravar: o organizador chega no meio dele.
    private static final long SEGURAR_MS = 400;

    @Autowired private AtividadeService atividadeService;
    @Autowired private UsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private AtividadeRepository atividadeRepository;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private TransactionTemplate transacao;

    private Long eventoId;
    private Long atividadeId;
    private LocalDateTime inicio;
    private final List<String> emails = new ArrayList<>();

    @BeforeEach
    void preparar() {
        for (int i = 0; i < 2; i++) {
            String email = "corrida" + i + ".j4@teste.com";
            usuarioService.cadastrar("Pessoa " + i, email, "segredo123");
            emails.add(email);
        }
        transacao.executeWithoutResult(status -> {
            inicio = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
            Evento evento = new Evento("Corrida J4", inicio.toLocalDate(), inicio.toLocalDate(),
                    categoriaRepository.findAll().getFirst(),
                    usuarioRepository.findByEmail(ORGANIZADOR).orElseThrow());
            evento.setStatus(StatusEvento.PUBLICADO);
            Atividade atividade = new Atividade("Palestra", "Prof. J4", TipoAtividade.PALESTRA,
                    inicio, inicio.plusHours(1), 30, 1);
            evento.adicionarAtividade(atividade);
            eventoRepository.save(evento);
            eventoId = evento.getId();
            atividadeId = atividade.getId();
        });
    }

    @AfterEach
    void limpar() {
        transacao.executeWithoutResult(status -> {
            inscricaoRepository.deleteAll(inscricaoRepository.findByAtividadeId(atividadeId));
            eventoRepository.findById(eventoId).ifPresent(eventoRepository::delete);
            emails.forEach(e -> usuarioRepository.findByEmail(e).ifPresent(usuarioRepository::delete));
        });
    }

    @Test
    void excluirDuranteUmaInscricaoEsperaEMostraAMensagem() throws Exception {
        CompletableFuture<Void> inscricao = inscreverSegurandoATrava(emails.getFirst());

        assertThatThrownBy(() -> atividadeService.excluir(atividadeId, ORGANIZADOR))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AtividadeService.MSG_EXCLUIR_COM_INSCRICOES);

        inscricao.get(10, TimeUnit.SECONDS);
        assertThat(atividadeRepository.findById(atividadeId)).isPresent();
        assertThat(inscricaoRepository.countByAtividadeId(atividadeId)).isEqualTo(1);
    }

    @Test
    void reduzirVagasDuranteUmaInscricaoContaOInscritoNovo() throws Exception {
        inscreverJa(emails.get(0));
        CompletableFuture<Void> inscricao = inscreverSegurandoATrava(emails.get(1));

        // Com 1 inscrito já gravado, 1 vaga parecia possível; a inscrição em andamento faz virar 2.
        assertThatThrownBy(() -> atividadeService.atualizar(atividadeId, formComVagas(1), ORGANIZADOR))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AtividadeService.MSG_VAGAS_MENOR_QUE_INSCRITOS.formatted(2));

        inscricao.get(10, TimeUnit.SECONDS);
        assertThat(atividadeRepository.findById(atividadeId).orElseThrow().getVagas()).isEqualTo(30);
    }

    // Outra thread: trava a atividade, avisa, segura a trava um pouco e grava a inscrição.
    // Só devolve depois que a trava foi pega, para o organizador chegar com a linha já travada.
    private CompletableFuture<Void> inscreverSegurandoATrava(String email) throws InterruptedException {
        CountDownLatch travou = new CountDownLatch(1);
        CompletableFuture<Void> futuro = CompletableFuture.runAsync(() -> transacao.executeWithoutResult(status -> {
            Atividade atividade = atividadeRepository.buscarComTrava(atividadeId).orElseThrow();
            travou.countDown();
            dormir();
            Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
            inscricaoRepository.saveAndFlush(new Inscricao(usuario, atividade));
        }));
        assertThat(travou.await(10, TimeUnit.SECONDS)).isTrue();
        return futuro;
    }

    private void inscreverJa(String email) {
        transacao.executeWithoutResult(status -> inscricaoRepository.save(new Inscricao(
                usuarioRepository.findByEmail(email).orElseThrow(),
                atividadeRepository.findById(atividadeId).orElseThrow())));
    }

    private AtividadeForm formComVagas(int vagas) {
        AtividadeForm form = new AtividadeForm();
        form.setTitulo("Palestra");
        form.setMinistrante("Prof. J4");
        form.setTipo(TipoAtividade.PALESTRA);
        form.setInicio(inicio);
        form.setFim(inicio.plusHours(1));
        form.setVagas(vagas);
        form.setCargaHoraria(1);
        return form;
    }

    private static void dormir() {
        try {
            Thread.sleep(SEGURAR_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
