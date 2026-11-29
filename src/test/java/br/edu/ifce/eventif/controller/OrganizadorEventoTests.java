package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
 * Testes da J3: RF05, RF06, RN02 (evento) e RS05.
 *
 * "Ana" e "Beto" são dois organizadores; cada teste age como Ana. Os eventos de Beto servem para
 * conferir o RS05 (trocar o id na URL dá 403).
 * @Transactional desfaz os dados criados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OrganizadorEventoTests {

    private static final String ANA = "ana-org@teste.com";
    private static final String BETO = "beto-org@teste.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    private Categoria categoria;
    private Usuario ana;
    private Usuario beto;

    @BeforeEach
    void preparar() {
        categoria = categoriaRepository.save(new Categoria("Categoria de teste"));
        ana = criarOrganizador("Ana", ANA);
        beto = criarOrganizador("Beto", BETO);
    }

    // ---------- Lista (tela 6) ----------

    @Test
    void listaSoOsEventosDoOrganizadorLogado() throws Exception {
        criarEvento("Evento da Ana", ana, StatusEvento.RASCUNHO);
        criarEvento("Evento do Beto", beto, StatusEvento.RASCUNHO);

        mockMvc.perform(get("/organizador/eventos").with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Evento da Ana")))
                .andExpect(content().string(not(containsString("Evento do Beto"))));
    }

    // ---------- Criar (RF05) ----------

    @Test
    void eventoNovoNasceEmRascunhoComOrganizadorDaSessao() throws Exception {
        // status e organizadorId forjados no POST são ignorados: o form não tem esses campos.
        mockMvc.perform(formularioValido(post("/organizador/eventos"),
                        "titulo", "Semana de Redes", "status", "PUBLICADO", "organizadorId", beto.getId().toString())
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("sucesso", "Evento salvo com sucesso."));

        Evento criado = eventosDe(ANA).getFirst();
        assertThat(criado.getTitulo()).isEqualTo("Semana de Redes");
        assertThat(criado.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
        assertThat(criado.getOrganizador().getEmail()).isEqualTo(ANA);
        assertThat(eventosDe(BETO)).isEmpty();
    }

    @Test
    void camposObrigatoriosVoltamComMensagemNoCampo() throws Exception {
        mockMvc.perform(post("/organizador/eventos")
                        .param("titulo", "  ")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Campo obrigatório.")));

        assertThat(eventosDe(ANA)).isEmpty();
    }

    // ---------- RN02 (evento) ----------

    @Test
    void dataFimAnteriorAoInicioERejeitada() throws Exception {
        mockMvc.perform(formularioValido(post("/organizador/eventos"), "dataInicio", "2026-12-10", "dataFim", "2026-12-09")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A data de fim não pode ser anterior à data de início.")));

        assertThat(eventosDe(ANA)).isEmpty();
    }

    @Test
    void eventoDeUmDiaEAceito() throws Exception {
        mockMvc.perform(formularioValido(post("/organizador/eventos"), "dataInicio", "2026-12-10", "dataFim", "2026-12-10")
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"));

        assertThat(eventosDe(ANA)).hasSize(1);
    }

    @Test
    void editarEncolhendoOPeriodoComAtividadeForaERejeitado() throws Exception {
        Evento evento = criarEvento("Congresso", ana, StatusEvento.RASCUNHO);   // 10 a 12/12
        evento.adicionarAtividade(new Atividade("Encerramento", "Prof. X", TipoAtividade.PALESTRA,
                LocalDateTime.of(2026, 12, 12, 9, 0), LocalDateTime.of(2026, 12, 12, 10, 0), 30, 1));

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}", evento.getId()),
                        "dataInicio", "2026-12-10", "dataFim", "2026-12-11")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Existem atividades fora do novo período do evento.")));

        assertThat(evento.getDataFim()).isEqualTo(LocalDate.of(2026, 12, 12));
    }

    @Test
    void editarAlteraOsDados() throws Exception {
        Evento evento = criarEvento("Evento antigo", ana, StatusEvento.RASCUNHO);

        mockMvc.perform(get("/organizador/eventos/{id}/editar", evento.getId()).with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Evento antigo")));

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}", evento.getId()), "titulo", "Evento novo")
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"));

        assertThat(evento.getTitulo()).isEqualTo("Evento novo");
    }

    // ---------- RF06: publicar e encerrar ----------

    @Test
    void publicarEDepoisEncerrar() throws Exception {
        // Encerrar só a partir do último dia: aqui o evento terminou ontem.
        LocalDate anteontem = LocalDate.now().minusDays(2);
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);
        evento.setDataInicio(anteontem);
        evento.setDataFim(anteontem.plusDays(1));
        evento.adicionarAtividade(new Atividade("Abertura", "Prof. X", TipoAtividade.PALESTRA,
                anteontem.atTime(9, 0), anteontem.atTime(10, 0), 30, 1));

        mockMvc.perform(post("/organizador/eventos/{id}/publicar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("sucesso", "Evento publicado."));
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.PUBLICADO);

        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Evento encerrado."));
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.ENCERRADO);
    }

    @Test
    void transicoesInvalidasMostramMensagem() throws Exception {
        Evento rascunho = criarEvento("Rascunho", ana, StatusEvento.RASCUNHO);
        Evento publicado = criarEvento("Publicado", ana, StatusEvento.PUBLICADO);

        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", rascunho.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", "Só é possível encerrar um evento publicado."));
        mockMvc.perform(post("/organizador/eventos/{id}/publicar", publicado.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", "Só é possível publicar um evento em rascunho."));

        assertThat(rascunho.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
        assertThat(publicado.getStatus()).isEqualTo(StatusEvento.PUBLICADO);
    }

    @Test
    void naoPublicaEventoSemAtividade() throws Exception {
        Evento evento = criarEvento("Sem atividades", ana, StatusEvento.RASCUNHO);

        mockMvc.perform(post("/organizador/eventos/{id}/publicar", evento.getId()).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("erro", "Cadastre pelo menos uma atividade antes de publicar o evento."));

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
    }

    // ---------- Evento encerrado fica congelado ----------

    @Test
    void eventoEncerradoNaoPodeSerEditado() throws Exception {
        Evento evento = criarEvento("Encerrado", ana, StatusEvento.ENCERRADO);
        String mensagem = "Não é possível editar um evento encerrado.";

        mockMvc.perform(get("/organizador/eventos/{id}/editar", evento.getId()).with(comoAna()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("erro", mensagem));
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}", evento.getId()), "titulo", "Mudou")
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos"))
                .andExpect(flash().attribute("erro", mensagem));
        // Formulário inválido também não abre a edição de um evento encerrado.
        mockMvc.perform(post("/organizador/eventos/{id}", evento.getId()).param("titulo", "")
                        .with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", mensagem));

        assertThat(evento.getTitulo()).isEqualTo("Encerrado");
    }

    @Test
    void listaNaoMostraEditarParaEventoEncerrado() throws Exception {
        Evento encerrado = criarEvento("Encerrado", ana, StatusEvento.ENCERRADO);
        Evento publicado = criarEvento("Publicado", ana, StatusEvento.PUBLICADO);

        mockMvc.perform(get("/organizador/eventos").with(comoAna()))
                .andExpect(content().string(not(containsString("/organizador/eventos/" + encerrado.getId() + "/editar"))))
                .andExpect(content().string(containsString("/organizador/eventos/" + publicado.getId() + "/editar")));
    }

    // ---------- Excluir ----------

    @Test
    void excluiSoEventoEmRascunho() throws Exception {
        Evento rascunho = criarEvento("Rascunho", ana, StatusEvento.RASCUNHO);
        Evento publicado = criarEvento("Publicado", ana, StatusEvento.PUBLICADO);

        mockMvc.perform(post("/organizador/eventos/{id}/excluir", rascunho.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Evento excluído."));
        mockMvc.perform(post("/organizador/eventos/{id}/excluir", publicado.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", "Só é possível excluir eventos em rascunho."));

        assertThat(eventoRepository.findById(rascunho.getId())).isEmpty();
        assertThat(eventoRepository.findById(publicado.getId())).isPresent();
    }

    // ---------- RS05: trocar o id na URL ----------

    @Test
    void eventoDeOutroOrganizadorDa403EmTodasAsRotas() throws Exception {
        Evento doBeto = criarEvento("Evento do Beto", beto, StatusEvento.RASCUNHO);
        Long id = doBeto.getId();

        mockMvc.perform(get("/organizador/eventos/{id}/editar", id).with(comoAna()))
                .andExpect(status().isForbidden());
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}", id)).with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        // Mesmo com o formulário inválido, quem não é dono recebe 403 (e não a página do formulário).
        mockMvc.perform(post("/organizador/eventos/{id}", id).param("titulo", "").with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizador/eventos/{id}/publicar", id).with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizador/eventos/{id}/encerrar", id).with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizador/eventos/{id}/excluir", id).with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(doBeto.getTitulo()).isEqualTo("Evento do Beto");
        assertThat(doBeto.getStatus()).isEqualTo(StatusEvento.RASCUNHO);
        assertThat(eventoRepository.findById(id)).isPresent();
    }

    @Test
    void idInexistenteDa404() throws Exception {
        mockMvc.perform(get("/organizador/eventos/{id}/editar", 999_999).with(comoAna()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/organizador/eventos/{id}/publicar", 999_999).with(comoAna()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    // ---------- auxiliares ----------

    private RequestPostProcessor comoAna() {
        return user(ANA).roles("ORGANIZADOR");
    }

    // Formulário válido de 10 a 12/12/2026. "sobrescrever" são pares nome, valor que trocam um campo
    // (o .param() do MockMvc acrescentaria um segundo valor em vez de trocar).
    private MockHttpServletRequestBuilder formularioValido(MockHttpServletRequestBuilder requisicao,
                                                           String... sobrescrever) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("titulo", "Evento de teste");
        campos.put("local", "Auditório");
        campos.put("dataInicio", "2026-12-10");
        campos.put("dataFim", "2026-12-12");
        campos.put("categoriaId", categoria.getId().toString());
        for (int i = 0; i < sobrescrever.length; i += 2) {
            campos.put(sobrescrever[i], sobrescrever[i + 1]);
        }
        campos.forEach(requisicao::param);
        return requisicao;
    }

    private Evento criarEvento(String titulo, Usuario organizador, StatusEvento status) {
        Evento evento = new Evento(titulo, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                categoria, organizador);
        evento.setStatus(status);
        return eventoRepository.save(evento);
    }

    // Atividade no primeiro dia do evento (10/12/2026), para ele poder ser publicado.
    private void adicionarAtividade(Evento evento) {
        evento.adicionarAtividade(new Atividade("Abertura", "Prof. X", TipoAtividade.PALESTRA,
                LocalDateTime.of(2026, 12, 10, 9, 0), LocalDateTime.of(2026, 12, 10, 10, 0), 30, 1));
    }

    private List<Evento> eventosDe(String email) {
        return eventoRepository.findByOrganizadorEmail(email, Sort.by("id"));
    }

    private Usuario criarOrganizador(String nome, String email) {
        Perfil perfil = perfilRepository.findByNome(Perfil.ORGANIZADOR)
                .orElseGet(() -> perfilRepository.save(new Perfil(Perfil.ORGANIZADOR)));
        Usuario usuario = new Usuario(nome, email, "hash");
        usuario.getPerfis().add(perfil);
        return usuarioRepository.save(usuario);
    }
}
