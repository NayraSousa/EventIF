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
 * RN05, RN04 e EX02 com requisições simultâneas (seção 9: "duas pessoas disputam a última vaga").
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
    private Long atividadeNoMesmoHorarioId;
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
            Atividade mesmoHorario = new Atividade("Mesmo horário", "Prof. N7", TipoAtividade.OFICINA,
                    amanha.plusMinutes(30), amanha.plusMinutes(90), 50, 1);
            evento.adicionarAtividade(atividade);
            evento.adicionarAtividade(mesmoHorario);
            eventoRepository.save(evento);   // cascade salva as atividades
            eventoId = evento.getId();
            atividadeId = atividade.getId();
            atividadeNoMesmoHorarioId = mesmoHorario.getId();
        });
    }

    @AfterEach
    void limpar() {
        transacao.executeWithoutResult(status -> {
            inscricaoRepository.deleteAll(inscricaoRepository.findByAtividadeId(atividadeId));
            inscricaoRepository.deleteAll(inscricaoRepository.findByAtividadeId(atividadeNoMesmoHorarioId));
            eventoRepository.deleteById(eventoId);
            emails.forEach(e -> usuarioRepository.findByEmail(e).ifPresent(usuarioRepository::delete));
        });
    }

    @Test
    void rn05SeisPessoasNaUltimaVagaSoUmaEntra() throws Exception {
        List<String> resultados = disputar(emails.stream().map(e -> new Tentativa(e, atividadeId)).toList());

        assertThat(inscricaoRepository.countByAtividadeId(atividadeId)).isEqualTo(1);
        assertThat(resultados).filteredOn("ok"::equals).hasSize(1);
        assertThat(resultados).filteredOn(InscricaoService.MSG_ESGOTADA::equals).hasSize(PESSOAS - 1);
    }

    @Test
    void rn04DuploCliqueCriaUmaInscricaoSo() throws Exception {
        String mesmaPessoa = emails.getFirst();
        List<String> resultados = disputar(List.of(
                new Tentativa(mesmaPessoa, atividadeId),
                new Tentativa(mesmaPessoa, atividadeId),
                new Tentativa(mesmaPessoa, atividadeId)));

        assertThat(inscricaoRepository.countByAtividadeId(atividadeId)).isEqualTo(1);
        assertThat(resultados).filteredOn("ok"::equals).hasSize(1);
        assertThat(resultados).filteredOn(InscricaoService.MSG_JA_INSCRITO::equals).hasSize(2);
    }

    @Test
    void ex02DuasAbasEmAtividadesNoMesmoHorarioSoUmaInscricaoEntra() throws Exception {
        String mesmaPessoa = emails.getFirst();
        // Repete algumas vezes: numa corrida, uma rodada só poderia passar por sorte.
        for (int rodada = 0; rodada < 5; rodada++) {
            List<String> resultados = disputar(List.of(
                    new Tentativa(mesmaPessoa, atividadeId),
                    new Tentativa(mesmaPessoa, atividadeNoMesmoHorarioId)));

            assertThat(resultados).filteredOn("ok"::equals).hasSize(1);
            assertThat(resultados).filteredOn(r -> r.contains("conflito")).hasSize(1);
            assertThat(inscricaoRepository.findByUsuarioEmail(mesmaPessoa)).hasSize(1);

            transacao.executeWithoutResult(s -> inscricaoRepository.deleteAll(inscricaoRepository.findByUsuarioEmail(mesmaPessoa)));
        }
    }

    private record Tentativa(String email, Long atividadeId) {
    }

    // Solta todas as threads no mesmo instante (o latch) e devolve "ok" ou a mensagem de cada uma.
    private List<String> disputar(List<Tentativa> tentativas) throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(tentativas.size());
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<String>> futuros = new ArrayList<>();
            for (Tentativa t : tentativas) {
                Callable<String> tentativa = () -> {
                    largada.await();
                    try {
                        inscricaoService.inscrever(t.email(), t.atividadeId());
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
