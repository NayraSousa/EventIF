package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.config.SeedUsuarios;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Testes da N2: tela de cadastro (RF01, RN01, RT03, RI02, RI03). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CadastroTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void visitanteVeOFormulario() throws Exception {
        mockMvc.perform(get("/cadastro"))
                .andExpect(status().isOk())
                .andExpect(view().name("cadastro"))
                .andExpect(content().string(containsString("name=\"email\"")));
    }

    @Test
    @WithMockUser
    void quemJaEstaLogadoNaoVeOCadastro() throws Exception {
        mockMvc.perform(get("/cadastro")).andExpect(redirectedUrl("/"));
    }

    @Test
    void cadastroValidoVaiParaOLoginComMensagem() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Ana")
                        .param("email", "ana.cadastro@teste.com")
                        .param("senha", "segredo123"))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("sucesso", "Conta criada com sucesso! Faça login."));
    }

    @Test
    void depoisDoCadastroAContaConsegueEntrarComoParticipante() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                .param("nome", "Bia")
                .param("email", "Bia.Cadastro@Teste.com")
                .param("senha", "segredo123"));

        mockMvc.perform(formLogin("/login").user("email", "bia.cadastro@teste.com").password("senha", "segredo123"))
                .andExpect(authenticated().withRoles("PARTICIPANTE"));
    }

    @Test
    void camposVaziosMostramErroEmCadaCampo() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "")
                        .param("email", "")
                        .param("senha", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("cadastro"))
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "nome", "email", "senha"))
                .andExpect(content().string(containsString("Campo obrigatório.")));
    }

    @Test
    void emailInvalidoESenhaCurtaMostramAsMensagensCombinadas() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Caio")
                        .param("email", "nao-e-email")
                        .param("senha", "123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("E-mail inválido.")))
                .andExpect(content().string(containsString("A senha deve ter pelo menos 6 caracteres.")))
                // o que a pessoa digitou continua no formulário
                .andExpect(content().string(containsString("value=\"Caio\"")));
    }

    @Test
    void senhaMaiorQue72CaracteresViraMensagemENaoErro500() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Davi")
                        .param("email", "davi.cadastro@teste.com")
                        .param("senha", "x".repeat(73)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A senha deve ter no máximo 72 caracteres")));
    }

    @Test
    void senhaComAcentosAcimaDe72BytesViraMensagemENaoErro500() throws Exception {
        // 40 caracteres, mas 80 bytes: passaria por um @Size(max = 72) e o BCrypt lançaria exceção.
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Çá")
                        .param("email", "acentos.cadastro@teste.com")
                        .param("senha", "ç".repeat(40)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "senha"))
                .andExpect(content().string(containsString("letras com acento contam como 2")));
    }

    @Test
    void senhaComAcentosDentroDos72BytesEAceita() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Çá")
                        .param("email", "acentos.ok.cadastro@teste.com")
                        .param("senha", "ç".repeat(36)))   // 72 bytes: exatamente o limite
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void rn01EmailDoSeedMostraMensagemNoCampoEmail() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Impostor")
                        .param("email", SeedUsuarios.EMAIL_ADMIN.toUpperCase())
                        .param("senha", "segredo123"))
                .andExpect(status().isOk())
                .andExpect(view().name("cadastro"))
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "email"))
                .andExpect(content().string(containsString("Já existe uma conta com este e-mail.")));
    }

    @Test
    void senhaVaziaMostraSoCampoObrigatorio() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Gil")
                        .param("email", "gil.cadastro@teste.com")
                        .param("senha", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Campo obrigatório.")))
                .andExpect(content().string(not(containsString("A senha deve ter pelo menos 6 caracteres."))));
    }

    @Test
    void emailRepetidoApareceJuntoComOsOutrosErros() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Impostor")
                        .param("email", "ADMIN@eventif.com")
                        .param("senha", ""))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "email", "senha"))
                .andExpect(content().string(containsString("Já existe uma conta com este e-mail.")))
                .andExpect(content().string(containsString("Campo obrigatório.")));
    }

    @Test
    void senhaNaoVoltaPreenchidaNaPagina() throws Exception {
        mockMvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Eva")
                        .param("email", "nao-e-email")
                        .param("senha", "MinhaSenhaSecreta"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("MinhaSenhaSecreta"))));
    }

    @Test
    void semTokenCsrfOCadastroERecusado() throws Exception {
        mockMvc.perform(post("/cadastro")
                        .param("nome", "Fabi")
                        .param("email", "fabi@teste.com")
                        .param("senha", "segredo123"))
                .andExpect(status().isForbidden());
    }
}
