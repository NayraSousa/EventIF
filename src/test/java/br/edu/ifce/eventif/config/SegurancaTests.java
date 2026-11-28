package br.edu.ifce.eventif.config;

import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da N1: RS01 a RS04 e RS07.
 *
 * "permitido" significa que a segurança deixou passar (não redirecionou para o login nem deu 403).
 * Hoje várias dessas rotas ainda respondem 404 porque os controllers não existem; quando existirem,
 * passam a responder 200 e os testes continuam valendo.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SegurancaTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static ResultMatcher permitido() {
        return resultado -> assertThat(resultado.getResponse().getStatus())
                .as("a segurança deveria deixar passar")
                .isNotIn(302, 401, 403);
    }

    private static ResultMatcher vaiParaLogin() {
        return redirectedUrlPattern("**/login");
    }

    // ---------- RS04: regras por URL ----------

    @Test
    void visitanteAcessaRotasPublicas() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/eventos/1")).andExpect(permitido());
        mockMvc.perform(get("/cadastro")).andExpect(permitido());
    }

    @Test
    void visitanteEmRotaProtegidaVaiParaLogin() throws Exception {
        mockMvc.perform(get("/organizador/eventos")).andExpect(vaiParaLogin());
        mockMvc.perform(get("/admin/categorias")).andExpect(vaiParaLogin());
        mockMvc.perform(get("/inscricoes")).andExpect(vaiParaLogin());
        mockMvc.perform(get("/certificados/1")).andExpect(vaiParaLogin());
        mockMvc.perform(get("/qualquer-outra-rota")).andExpect(vaiParaLogin());
    }

    @Test
    @WithMockUser(roles = "PARTICIPANTE")
    void participanteSoAcessaInscricoesECertificados() throws Exception {
        mockMvc.perform(get("/inscricoes")).andExpect(permitido());
        // Id que não existe (404): o 1 é um evento do SeedEventos, e o certificado dele responderia com o
        // redirect da RN07, que aqui pareceria bloqueio da segurança.
        mockMvc.perform(get("/certificados/999999")).andExpect(permitido());
        mockMvc.perform(get("/organizador/eventos")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ORGANIZADOR")
    void organizadorSoAcessaAreaDoOrganizador() throws Exception {
        mockMvc.perform(get("/organizador/eventos")).andExpect(permitido());
        mockMvc.perform(get("/inscricoes")).andExpect(status().isForbidden());
        mockMvc.perform(get("/certificados/1")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/categorias")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminSoAcessaAreaAdministrativa() throws Exception {
        mockMvc.perform(get("/admin/categorias")).andExpect(permitido());
        mockMvc.perform(get("/admin/usuarios")).andExpect(permitido());
        mockMvc.perform(get("/organizador/eventos")).andExpect(status().isForbidden());
        mockMvc.perform(get("/inscricoes")).andExpect(status().isForbidden());
    }

    // ---------- RS07: menu conforme o perfil ----------

    @Test
    void menuDoVisitante() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(content().string(containsString("Entrar")))
                .andExpect(content().string(containsString("Criar conta")))
                .andExpect(content().string(not(containsString("Sair"))))
                .andExpect(content().string(not(containsString("Minhas inscrições"))));
    }

    @Test
    @WithMockUser(roles = "PARTICIPANTE")
    void menuDoParticipante() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(content().string(containsString("Minhas inscrições")))
                .andExpect(content().string(containsString("Sair")))
                .andExpect(content().string(not(containsString("Meus eventos"))))
                .andExpect(content().string(not(containsString("Usuários"))))
                .andExpect(content().string(not(containsString("Entrar"))));
    }

    @Test
    @WithMockUser(roles = "ORGANIZADOR")
    void menuDoOrganizador() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(content().string(containsString("Meus eventos")))
                .andExpect(content().string(not(containsString("Minhas inscrições"))))
                .andExpect(content().string(not(containsString("Usuários"))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void menuDoAdmin() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(content().string(containsString("Categorias")))
                .andExpect(content().string(containsString("Usuários")))
                .andExpect(content().string(not(containsString("Minhas inscrições"))))
                .andExpect(content().string(not(containsString("Meus eventos"))));
    }

    // ---------- RS01, RS02, RS03: login de verdade contra o banco ----------
    // @Transactional desfaz os dados criados ao fim de cada teste.

    @Test
    @Transactional
    void loginComSenhaCorretaAutenticaComOPerfilDoBanco() throws Exception {
        criarUsuario("ana@teste.com", "segredo123", true, Perfil.PARTICIPANTE);

        mockMvc.perform(formLogin("/login").user("email", "ana@teste.com").password("senha", "segredo123"))
                .andExpect(authenticated().withUsername("ana@teste.com").withRoles("PARTICIPANTE"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    @Transactional
    void loginIgnoraMaiusculasEEspacosNoEmail() throws Exception {
        criarUsuario("bia@teste.com", "segredo123", true, Perfil.ORGANIZADOR);

        mockMvc.perform(formLogin("/login").user("email", "  BIA@Teste.com ").password("senha", "segredo123"))
                .andExpect(authenticated().withRoles("ORGANIZADOR"));
    }

    @Test
    @Transactional
    void loginComSenhaErradaVoltaComErro() throws Exception {
        criarUsuario("caio@teste.com", "segredo123", true, Perfil.PARTICIPANTE);

        mockMvc.perform(formLogin("/login").user("email", "caio@teste.com").password("senha", "errada"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?erro"));
    }

    @Test
    void loginComEmailInexistenteVoltaComErro() throws Exception {
        mockMvc.perform(formLogin("/login").user("email", "ninguem@teste.com").password("senha", "qualquer"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?erro"));
    }

    @Test
    @Transactional
    void usuarioInativoNaoEntra() throws Exception {
        criarUsuario("davi@teste.com", "segredo123", false, Perfil.PARTICIPANTE);

        mockMvc.perform(formLogin("/login").user("email", "davi@teste.com").password("senha", "segredo123"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?inativo"));
    }

    @Test
    @Transactional
    void senhaFicaGuardadaComBCrypt() {
        Usuario usuario = criarUsuario("eva@teste.com", "segredo123", true, Perfil.PARTICIPANTE);

        assertThat(passwordEncoder).isInstanceOf(BCryptPasswordEncoder.class);
        assertThat(usuario.getSenha()).startsWith("$2a$").isNotEqualTo("segredo123");
    }

    @Test
    void logoutVoltaParaOLoginComMensagem() throws Exception {
        mockMvc.perform(logout()).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    @WithMockUser
    void quemJaEstaLogadoNaoVeOLoginDeNovo() throws Exception {
        mockMvc.perform(get("/login")).andExpect(redirectedUrl("/"));
    }

    private Usuario criarUsuario(String email, String senha, boolean ativo, String nomePerfil) {
        Perfil perfil = perfilRepository.findByNome(nomePerfil)
                .orElseGet(() -> perfilRepository.save(new Perfil(nomePerfil)));
        Usuario usuario = new Usuario("Teste", email, passwordEncoder.encode(senha));
        usuario.setAtivo(ativo);
        usuario.getPerfis().add(perfil);
        return usuarioRepository.save(usuario);
    }
}
