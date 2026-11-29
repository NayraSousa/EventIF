package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regras de data do evento e da presença (decisões da revisão de 29/11):
 *
 * - Encerrar só a partir do último dia do evento.
 * - Cancelar (novo status CANCELADO) só antes do início da primeira atividade.
 * - Presença só a partir do início da atividade.
 * - Quem teve o perfil de organizador retirado com a sessão aberta não cria evento.
 *
 * Todas as datas são relativas a hoje, porque as regras comparam com LocalDate.now() e LocalDateTime.now().
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegrasDeDatasTests {

    private static final String ANA = "ana.datas@teste.com";
    private static final String LIA = "lia.datas@teste.com";
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired private MockMvc mockMvc;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PerfilRepository perfilRepository;
    @Autowired private EntityManager entityManager;

    private Categoria categoria;
    private Usuario ana;
    private Usuario lia;

    @BeforeEach
    void preparar() {
        categoria = categoriaRepository.save(new Categoria("Categoria de datas"));
        ana = criarUsuario("Ana", ANA, Perfil.ORGANIZADOR);
        lia = criarUsuario("Lia", LIA, Perfil.PARTICIPANTE);
    }

    // ---------- Encerrar ----------

    @Test
    void encerrarAntesDoUltimoDiaERecusado() throws Exception {
        LocalDate daquiATres = LocalDate.now().plusDays(3);
        Evento evento = evento(daquiATres, daquiATres.plusDays(1), daquiATres.atTime(9, 0));

        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("erro", "O evento só pode ser encerrado a partir do último dia ("
                        + daquiATres.plusDays(1).format(DATA) + ")."));

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.PUBLICADO);
    }

    @Test
    void encerraNoUltimoDia() throws Exception {
        LocalDate ontem = LocalDate.now().minusDays(1);
        Evento evento = evento(ontem, LocalDate.now(), ontem.atTime(9, 0));

        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Evento encerrado."));

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.ENCERRADO);
    }

    // ---------- Cancelar ----------

    @Test
    void listaMostraCancelarAntesDoInicioEEncerrarSoNoFim() throws Exception {
        LocalDate amanha = LocalDate.now().plusDays(1);
        evento(amanha, amanha.plusDays(1), amanha.atTime(9, 0));

        mockMvc.perform(get("/organizador/eventos").with(comoAna()))
                .andExpect(content().string(containsString("Cancelar evento")))
                .andExpect(content().string(not(containsString(">Encerrar</button>"))));
    }

    @Test
    void cancelarAntesDoInicioTiraOEventoDaHomeEMarcaAsInscricoes() throws Exception {
        LocalDate amanha = LocalDate.now().plusDays(1);
        Evento evento = evento(amanha, amanha, amanha.atTime(9, 0));
        Inscricao inscricao = inscricaoRepository.save(new Inscricao(lia, evento.getAtividades().getFirst()));

        mockMvc.perform(post("/organizador/eventos/{id}/cancelar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("sucesso", "Evento cancelado."));
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.CANCELADO);

        // Sai da home e a página pública some.
        mockMvc.perform(get("/")).andExpect(content().string(not(containsString("Evento de datas"))));
        mockMvc.perform(get("/eventos/{id}", evento.getId())).andExpect(status().isNotFound());

        // A inscrição fica no histórico, sem botão de cancelar e sem aceitar o POST.
        mockMvc.perform(get("/inscricoes").with(comoLia()))
                .andExpect(content().string(containsString("Evento cancelado")))
                .andExpect(content().string(not(containsString("/inscricoes/" + inscricao.getId() + "/cancelar"))));
        mockMvc.perform(post("/inscricoes/{id}/cancelar", inscricao.getId()).with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("erro", "Esta inscrição não pode ser cancelada: o evento foi cancelado."));
        assertThat(inscricaoRepository.findById(inscricao.getId())).isPresent();
    }

    @Test
    void naoCancelaDepoisDoInicioEAListaDizQuandoEncerrar() throws Exception {
        LocalDate ontem = LocalDate.now().minusDays(1);
        LocalDate amanha = LocalDate.now().plusDays(1);
        Evento evento = evento(ontem, amanha, ontem.atTime(9, 0));

        mockMvc.perform(post("/organizador/eventos/{id}/cancelar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro",
                        "Não é possível cancelar: o evento já começou. Encerre-o a partir do último dia."));
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.PUBLICADO);

        mockMvc.perform(get("/organizador/eventos").with(comoAna()))
                .andExpect(content().string(containsString("Encerrar a partir de " + amanha.format(DATA))))
                .andExpect(content().string(not(containsString("Cancelar evento"))));
    }

    @Test
    void soCancelaEventoPublicado() throws Exception {
        LocalDate amanha = LocalDate.now().plusDays(1);
        Evento evento = evento(amanha, amanha, amanha.atTime(9, 0));
        evento.setStatus(StatusEvento.RASCUNHO);

        mockMvc.perform(post("/organizador/eventos/{id}/cancelar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", "Só é possível cancelar um evento publicado."));
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
    }

    @Test
    void eventoCanceladoFicaCongelado() throws Exception {
        LocalDate amanha = LocalDate.now().plusDays(1);
        Evento evento = evento(amanha, amanha, amanha.atTime(9, 0));
        Atividade atividade = evento.getAtividades().getFirst();
        evento.setStatus(StatusEvento.CANCELADO);

        mockMvc.perform(get("/organizador/eventos/{id}/editar", evento.getId()).with(comoAna()))
                .andExpect(flash().attribute("erro", "Não é possível editar um evento cancelado."));
        mockMvc.perform(get("/organizador/eventos/{id}/atividades", evento.getId()).with(comoAna()))
                .andExpect(content().string(containsString("Este evento foi cancelado.")))
                .andExpect(content().string(not(containsString("Nova atividade"))));
        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", atividade.getId()).with(comoAna()))
                .andExpect(content().string(containsString("Este evento foi cancelado. Não há presença para registrar.")))
                .andExpect(content().string(not(containsString("Salvar presença"))));
        mockMvc.perform(post("/organizador/atividades/{id}/excluir", atividade.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", "Não é possível editar um evento cancelado."));
    }

    @Test
    void inscricaoEmEventoCanceladoNaoOcupaAAgenda() throws Exception {
        LocalDate amanha = LocalDate.now().plusDays(1);
        Evento cancelado = evento(amanha, amanha, amanha.atTime(9, 0));
        inscricaoRepository.save(new Inscricao(lia, cancelado.getAtividades().getFirst()));
        cancelado.setStatus(StatusEvento.CANCELADO);
        Evento outro = evento(amanha, amanha, amanha.atTime(9, 0));   // mesmo horário

        mockMvc.perform(post("/inscricoes").param("atividadeId", outro.getAtividades().getFirst().getId().toString())
                        .with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    // ---------- Presença ----------

    @Test
    void presencaSoAPartirDoInicioDaAtividade() throws Exception {
        LocalDate amanha = LocalDate.now().plusDays(1);
        Evento evento = evento(amanha, amanha, amanha.atTime(9, 0));
        Atividade atividade = evento.getAtividades().getFirst();
        Inscricao inscricao = inscricaoRepository.save(new Inscricao(lia, atividade));
        String aviso = "A presença só pode ser registrada a partir do início da atividade ("
                + amanha.format(DATA) + " 09:00).";

        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", atividade.getId()).with(comoAna()))
                .andExpect(content().string(containsString(aviso)))
                .andExpect(content().string(not(containsString("Salvar presença"))));
        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", atividade.getId())
                        .param("presentes", inscricao.getId().toString()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", aviso));

        entityManager.flush();
        entityManager.clear();
        assertThat(inscricaoRepository.findById(inscricao.getId()).orElseThrow().isPresente()).isFalse();
    }

    @Test
    void presencaLiberadaDepoisDoInicio() throws Exception {
        LocalDate hoje = LocalDate.now();
        Evento evento = evento(hoje.minusDays(1), hoje, hoje.minusDays(1).atTime(9, 0));
        Atividade atividade = evento.getAtividades().getFirst();
        Inscricao inscricao = inscricaoRepository.save(new Inscricao(lia, atividade));

        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", atividade.getId())
                        .param("presentes", inscricao.getId().toString()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Presença salva (1 presente)."));
    }

    // ---------- Perfil conferido no banco ----------

    @Test
    void organizadorRebaixadoComASessaoAbertaNaoCriaEvento() throws Exception {
        // No banco a pessoa já é PARTICIPANTE; a sessão ainda diz ORGANIZADOR (só muda no próximo login).
        criarUsuario("Rafa", "rafa.datas@teste.com", Perfil.PARTICIPANTE);
        LocalDate amanha = LocalDate.now().plusDays(1);

        mockMvc.perform(post("/organizador/eventos")
                        .param("titulo", "Evento do Rafa").param("dataInicio", amanha.toString())
                        .param("dataFim", amanha.toString()).param("categoriaId", categoria.getId().toString())
                        .with(user("rafa.datas@teste.com").roles("ORGANIZADOR")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Só organizadores podem criar eventos. Se o seu perfil mudou, saia e entre de novo.")));

        assertThat(eventoRepository.findByOrganizadorEmail("rafa.datas@teste.com", Sort.unsorted())).isEmpty();
    }

    // ---------- auxiliares ----------

    // Evento PUBLICADO da Ana com uma atividade de 2 horas no horário dado.
    private Evento evento(LocalDate inicio, LocalDate fim, LocalDateTime inicioDaAtividade) {
        Evento evento = new Evento("Evento de datas", inicio, fim, categoria, ana);
        evento.adicionarAtividade(new Atividade("Palestra", "Prof. X", TipoAtividade.PALESTRA,
                inicioDaAtividade, inicioDaAtividade.plusHours(2), 30, 2));
        evento.setStatus(StatusEvento.PUBLICADO);
        return eventoRepository.save(evento);   // cascade salva a atividade
    }

    private RequestPostProcessor comoAna() {
        return user(ANA).roles("ORGANIZADOR");
    }

    private RequestPostProcessor comoLia() {
        return user(LIA).roles("PARTICIPANTE");
    }

    private Usuario criarUsuario(String nome, String email, String nomePerfil) {
        Usuario usuario = new Usuario(nome, email, "hash");
        usuario.getPerfis().add(perfilRepository.findByNome(nomePerfil).orElseThrow());
        return usuarioRepository.save(usuario);
    }
}
