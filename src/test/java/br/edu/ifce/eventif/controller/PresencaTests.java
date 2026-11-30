package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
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
 * Testes da J5: RF08 (inscritos e presença em lote), RS05 na tela 9 e evento encerrado congelado.
 *
 * "Ana" e "Beto" são organizadores; cada teste age como Ana. Lia, Rui e Zé são participantes
 * inscritos na oficina da Ana. @Transactional desfaz os dados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PresencaTests {

    private static final String ANA = "ana-org@teste.com";
    private static final String BETO = "beto-org@teste.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private AtividadeRepository atividadeRepository;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PerfilRepository perfilRepository;

    private Categoria categoria;
    private Usuario beto;
    private Evento evento;
    private Atividade oficina;
    private Inscricao lia;
    private Inscricao rui;
    private Inscricao ze;

    @BeforeEach
    void preparar() {
        categoria = categoriaRepository.save(new Categoria("Categoria de teste"));
        Usuario ana = criarUsuario("Ana", ANA, Perfil.ORGANIZADOR);
        beto = criarUsuario("Beto", BETO, Perfil.ORGANIZADOR);

        evento = criarEvento("Semana de Redes", ana, StatusEvento.PUBLICADO);
        oficina = criarAtividade(evento, "Oficina de Git");
        lia = inscrever(oficina, "Lia", "lia@teste.com");
        rui = inscrever(oficina, "Rui", "rui@teste.com");
        ze = inscrever(oficina, "Zé", "ze@teste.com");
    }

    // ---------- Tela 9: lista ----------

    @Test
    void listaOsInscritosComUmCheckboxPorInscricao() throws Exception {
        lia.setPresente(true);

        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", oficina.getId()).with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Oficina de Git")))
                .andExpect(content().string(containsString("lia@teste.com")))
                .andExpect(content().string(containsString("rui@teste.com")))
                .andExpect(content().string(containsString("3 / 30")))
                .andExpect(content().string(matchesPattern(checkbox(lia, "checked"))))
                .andExpect(content().string(not(matchesPattern(checkbox(rui, "checked")))))
                .andExpect(content().string(not(matchesPattern(checkbox(lia, "disabled")))))
                .andExpect(content().string(containsString("Salvar presença")));
    }

    @Test
    void telaDeAtividadesTemOBotaoInscritos() throws Exception {
        mockMvc.perform(get("/organizador/eventos/{id}/atividades", evento.getId()).with(comoAna()))
                .andExpect(content().string(containsString("/organizador/atividades/" + oficina.getId() + "/inscritos")));
    }

    // ---------- RF08: presença em lote ----------

    @Test
    void marcadosFicamPresentesEDesmarcadosAusentes() throws Exception {
        lia.setPresente(true);   // estava presente e foi desmarcada

        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", oficina.getId())
                        .param("presentes", rui.getId().toString(), ze.getId().toString())
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/atividades/" + oficina.getId() + "/inscritos"))
                .andExpect(flash().attribute("sucesso", "Presença salva (2 presentes)."));

        assertThat(lia.isPresente()).isFalse();
        assertThat(rui.isPresente()).isTrue();
        assertThat(ze.isPresente()).isTrue();
    }

    @Test
    void nenhumMarcadoDeixaTodosAusentes() throws Exception {
        lia.setPresente(true);
        rui.setPresente(true);

        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", oficina.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Presença salva (0 presentes)."));

        assertThat(lia.isPresente()).isFalse();
        assertThat(rui.isPresente()).isFalse();
        assertThat(ze.isPresente()).isFalse();
    }

    @Test
    void inscricaoDeOutraAtividadeForjadaNoPostEIgnorada() throws Exception {
        Atividade outra = criarAtividade(evento, "Outra atividade");
        Inscricao deOutra = inscrever(outra, "Ivo", "ivo@teste.com");

        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", oficina.getId())
                        .param("presentes", lia.getId().toString(), deOutra.getId().toString())
                        .with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Presença salva (1 presente)."));

        assertThat(lia.isPresente()).isTrue();
        assertThat(deOutra.isPresente()).isFalse();
    }

    // ---------- Evento encerrado fica congelado ----------

    @Test
    void eventoEncerradoMostraAPresencaSoParaLeitura() throws Exception {
        lia.setPresente(true);
        evento.setStatus(StatusEvento.ENCERRADO);

        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", oficina.getId()).with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A presença não pode mais ser alterada.")))
                .andExpect(content().string(matchesPattern(checkbox(lia, "checked"))))
                .andExpect(content().string(matchesPattern(checkbox(lia, "disabled"))))
                .andExpect(content().string(not(containsString("Salvar presença"))));

        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", oficina.getId())
                        .param("presentes", rui.getId().toString())
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/atividades/" + oficina.getId() + "/inscritos"))
                .andExpect(flash().attribute("erro", "Não é possível editar um evento encerrado."));

        assertThat(lia.isPresente()).isTrue();
        assertThat(rui.isPresente()).isFalse();
    }

    @Test
    void telaDeAtividadesDeEventoEncerradoMantemOBotaoInscritos() throws Exception {
        evento.setStatus(StatusEvento.ENCERRADO);

        mockMvc.perform(get("/organizador/eventos/{id}/atividades", evento.getId()).with(comoAna()))
                .andExpect(content().string(containsString("/organizador/atividades/" + oficina.getId() + "/inscritos")))
                .andExpect(content().string(not(containsString("/organizador/atividades/" + oficina.getId() + "/editar"))));
    }

    // ---------- RS05 ----------

    @Test
    void atividadeDeOutroOrganizadorDa403() throws Exception {
        Evento doBeto = criarEvento("Evento do Beto", beto, StatusEvento.PUBLICADO);
        Atividade atividadeDoBeto = criarAtividade(doBeto, "Atividade do Beto");
        Inscricao inscricao = inscrever(atividadeDoBeto, "Eva", "eva@teste.com");

        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", atividadeDoBeto.getId()).with(comoAna()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", atividadeDoBeto.getId())
                        .param("presentes", inscricao.getId().toString())
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(inscricao.isPresente()).isFalse();
    }

    @Test
    void participanteNaoAcessaATelaDeInscritos() throws Exception {
        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", oficina.getId())
                        .with(user("lia@teste.com").roles("PARTICIPANTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void atividadeInexistenteDa404() throws Exception {
        mockMvc.perform(get("/organizador/atividades/{id}/inscritos", 999_999).with(comoAna()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/organizador/atividades/{id}/inscritos", 999_999).with(comoAna()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    // ---------- auxiliares ----------

    // Regex: a página tem o checkbox desta inscrição com o atributo pedido (em qualquer ordem).
    private static String checkbox(Inscricao inscricao, String atributo) {
        return "(?s).*<input(?=[^>]*name=\"presentes\")(?=[^>]*value=\"" + inscricao.getId() + "\")"
                + "(?=[^>]*\\s" + atributo + ")[^>]*>.*";
    }

    private RequestPostProcessor comoAna() {
        return user(ANA).roles("ORGANIZADOR");
    }

    // Datas no passado: a presença só pode ser marcada a partir do início da atividade.
    private static final LocalDate INICIO = LocalDate.now().minusDays(2);

    private Evento criarEvento(String titulo, Usuario organizador, StatusEvento status) {
        Evento novo = new Evento(titulo, INICIO, INICIO.plusDays(2), categoria, organizador);
        novo.setStatus(status);
        return eventoRepository.save(novo);
    }

    private Atividade criarAtividade(Evento dono, String titulo) {
        Atividade atividade = new Atividade(titulo, "Prof. X", TipoAtividade.OFICINA,
                INICIO.atTime(9, 0), INICIO.atTime(11, 0), 30, 2);
        dono.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }

    private Inscricao inscrever(Atividade atividade, String nome, String email) {
        Usuario participante = criarUsuario(nome, email, Perfil.PARTICIPANTE);
        return inscricaoRepository.save(new Inscricao(participante, atividade));
    }

    private Usuario criarUsuario(String nome, String email, String nomePerfil) {
        Perfil perfil = perfilRepository.findByNome(nomePerfil)
                .orElseGet(() -> perfilRepository.save(new Perfil(nomePerfil)));
        Usuario usuario = new Usuario(nome, email, "hash");
        usuario.getPerfis().add(perfil);
        return usuarioRepository.save(usuario);
    }
}
