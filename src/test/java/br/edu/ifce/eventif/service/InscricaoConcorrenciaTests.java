package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.config.SeedUsuarios;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RN05 e RN04 com requisições simultâneas (seção 9: "duas pessoas disputam a última vaga").
 *
 * Sem @Transactional de propósito: cada thread precisa da sua própria transação, como duas
 * requisições de verdade. Por isso os dados são apagados no @AfterEach.
 */
@SpringBootTest
class InscricaoConcorrenciaTests {

    private static final int PESSOAS = 6;

    @Autowired private InscricaoService inscricaoService;
    @Autowired private UsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private TransactionTemplate transacao;

    private Long eventoId;
    private Long atividadeId;
    private final List<String> emails = new ArrayList<>();

    @BeforeEach
    void preparar() {
        for (int i = 0; i < PESSOAS; i++) {
            String email = "corrida" + i + ".n5@teste.com";
            usuarioService.cadastrar("Pessoa " + i, email, "segredo123");
            emails.add(email);
        }
        transacao.executeWithoutResult(status -> {
            LocalDateTime amanha = LocalDateTime.now().plusDays(1);
            Evento evento = new Evento("Corrida N5", amanha.toLocalDate(), amanha.toLocalDate(),
                    categoriaRepository.findAll().getFirst(),
                    usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR).orElseThrow());
            evento.setStatus(StatusEvento.PUBLICADO);
            Atividade atividade = new Atividade("Última vaga", "Prof. N5", TipoAtividade.PALESTRA,
                    amanha, amanha.plusHours(1), 1, 1);
            evento.adicionarAtividade(atividade);
            eventoRepository.save(evento);   // cascade salva a atividade
            eventoId = evento.getId();
            atividadeId = atividade.getId();
        });
    }

    @AfterEach
    void limpar() {
        transacao.executeWithoutResult(status -> {
            inscricaoRepository.deleteAll(inscricaoRepository.findByAtividadeId(atividadeId));
            eventoRepository.deleteById(eventoId);
            emails.forEach(e -> usuarioRepository.findByEmail(e).ifPresent(usuarioRepository::delete));
        });
    }

    @Test
    void rn05SeisPessoasNaUltimaVagaSoUmaEntra() throws Exception {
        List<String> resultados = disputar(emails);

        assertThat(inscricaoRepository.countByAtividadeId(atividadeId)).isEqualTo(1);
        assertThat(resultados).filteredOn("ok"::equals).hasSize(1);
        assertThat(resultados).filteredOn(InscricaoService.MSG_ESGOTADA::equals).hasSize(PESSOAS - 1);
    }

    @Test
    void rn04DuploCliqueCriaUmaInscricaoSo() throws Exception {
        String mesmaPessoa = emails.getFirst();
        List<String> resultados = disputar(List.of(mesmaPessoa, mesmaPessoa, mesmaPessoa));

        assertThat(inscricaoRepository.countByAtividadeId(atividadeId)).isEqualTo(1);
        assertThat(resultados).filteredOn("ok"::equals).hasSize(1);
        assertThat(resultados).filteredOn(InscricaoService.MSG_JA_INSCRITO::equals).hasSize(2);
    }

    // Solta todas as threads no mesmo instante (o latch) e devolve "ok" ou a mensagem de cada uma.
    private List<String> disputar(List<String> participantes) throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(participantes.size());
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<String>> futuros = new ArrayList<>();
            for (String email : participantes) {
                Callable<String> tentativa = () -> {
                    largada.await();
                    try {
                        inscricaoService.inscrever(email, atividadeId);
                        return "ok";
                    } catch (BusinessException e) {
                        return e.getMessage();
                    }
                };
                futuros.add(threads.submit(tentativa));
            }
            largada.countDown();
            List<String> resultados = new ArrayList<>();
            for (Future<String> futuro : futuros) {
                resultados.add(futuro.get(20, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            threads.shutdownNow();
        }
    }
}
