package br.edu.ifce.eventif.config;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da J7 (RT04): o SeedEventos roda na subida da aplicação, inclusive nos testes, então os
 * dados já estão no banco quando cada teste começa. @Transactional desfaz o que os testes mudam.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SeedEventosTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private SeedEventos seedEventos;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void criaOEventoPublicadoComDatasRelativasAHoje() {
        Evento publicado = evento(SeedEventos.EVENTO_PUBLICADO);

        assertThat(publicado.getStatus()).isEqualTo(StatusEvento.PUBLICADO);
        assertThat(publicado.getOrganizador().getEmail()).isEqualTo(SeedUsuarios.EMAIL_ORGANIZADOR);
        assertThat(publicado.getCategoria().getNome()).isEqualTo(SeedUsuarios.CATEGORIA_SEMANA);
        assertThat(publicado.getDataInicio()).isEqualTo(LocalDate.now().plusDays(7));
        assertThat(publicado.getAtividades()).hasSize(3)
                .allSatisfy(a -> assertThat(a.getInicio()).isAfter(LocalDateTime.now()));
        assertThat(publicado.getAtividades()).allSatisfy(a -> dentroDoPeriodo(a, publicado));
    }

    @Test
    void criaOEventoEncerradoComPresencaDoParticipante() {
        Evento encerrado = evento(SeedEventos.EVENTO_ENCERRADO);

        assertThat(encerrado.getStatus()).isEqualTo(StatusEvento.ENCERRADO);
        assertThat(encerrado.getCategoria().getNome()).isEqualTo(SeedUsuarios.CATEGORIA_CONGRESSO);
        assertThat(encerrado.getDataFim()).isBefore(LocalDate.now());
        assertThat(encerrado.getAtividades()).hasSize(3).allSatisfy(a -> dentroDoPeriodo(a, encerrado));

        List<Inscricao> presencas = inscricaoRepository
                .findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrueOrderByAtividadeInicioAsc(
                        encerrado.getId(), SeedUsuarios.EMAIL_PARTICIPANTE);
        assertThat(presencas).hasSize(2);
    }

    @Test
    void eventoPublicadoApareceNaHomeEAceitaInscricao() throws Exception {
        Evento publicado = evento(SeedEventos.EVENTO_PUBLICADO);
        Atividade abertura = publicado.getAtividades().getFirst();

        mockMvc.perform(get("/"))
                .andExpect(content().string(containsString("/eventos/" + publicado.getId())))
                .andExpect(content().string(not(containsString("/eventos/" + evento(SeedEventos.EVENTO_ENCERRADO).getId()))));

        mockMvc.perform(post("/inscricoes").param("atividadeId", abertura.getId().toString())
                        .with(comoParticipante()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    @Test
    void participanteJaTemCertificadoDoEventoEncerrado() throws Exception {
        Evento encerrado = evento(SeedEventos.EVENTO_ENCERRADO);

        mockMvc.perform(get("/inscricoes").with(comoParticipante()))
                .andExpect(content().string(containsString("/certificados/" + encerrado.getId())));

        mockMvc.perform(get("/certificados/{id}", encerrado.getId()).with(comoParticipante()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Docker para iniciantes")))
                .andExpect(content().string(not(containsString("Testes automatizados com JUnit"))))
                .andExpect(content().string(containsString("5 horas")));
    }

    @Test
    void rodarDeNovoNaoDuplica() {
        int antes = eventosDoOrganizador().size();

        seedEventos.run();
        seedEventos.run();

        assertThat(eventosDoOrganizador()).hasSize(antes);
        assertThat(eventosDoOrganizador()).filteredOn(e -> e.getTitulo().equals(SeedEventos.EVENTO_PUBLICADO)).hasSize(1);
        assertThat(eventosDoOrganizador()).filteredOn(e -> e.getTitulo().equals(SeedEventos.EVENTO_ENCERRADO)).hasSize(1);
    }

    @Test
    void eventoRenomeadoNaoEhCriadoDeNovo() {
        int antes = eventosDoOrganizador().size();
        evento(SeedEventos.EVENTO_PUBLICADO).setTitulo("Semana de Computação 2026");
        entityManager.flush();

        seedEventos.run();

        assertThat(eventosDoOrganizador()).hasSize(antes);
        assertThat(eventosDoOrganizador()).noneMatch(e -> e.getTitulo().equals(SeedEventos.EVENTO_PUBLICADO));
    }

    // ---------- auxiliares ----------

    private RequestPostProcessor comoParticipante() {
        return user(SeedUsuarios.EMAIL_PARTICIPANTE).roles("PARTICIPANTE");
    }

    private List<Evento> eventosDoOrganizador() {
        return eventoRepository.findByOrganizadorEmail(SeedUsuarios.EMAIL_ORGANIZADOR, Sort.by("id"));
    }

    private Evento evento(String titulo) {
        return eventosDoOrganizador().stream()
                .filter(e -> e.getTitulo().equals(titulo))
                .findFirst()
                .orElseThrow(() -> new AssertionError("O seed não criou o evento " + titulo));
    }

    // RN02: o seed passa direto pelos repositories, então confere aqui que as atividades cabem no evento.
    private static void dentroDoPeriodo(Atividade atividade, Evento evento) {
        assertThat(atividade.getFim()).isAfter(atividade.getInicio());
        assertThat(atividade.getInicio().toLocalDate()).isAfterOrEqualTo(evento.getDataInicio());
        assertThat(atividade.getFim().toLocalDate()).isBeforeOrEqualTo(evento.getDataFim());
    }
}
