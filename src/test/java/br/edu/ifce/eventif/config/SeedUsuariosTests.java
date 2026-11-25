package br.edu.ifce.eventif.config;

import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;

/**
 * Testes da N3. O seed roda sozinho quando o contexto do Spring sobe para os testes,
 * então aqui só conferimos o resultado.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SeedUsuariosTests {

    @Autowired
    private SeedUsuarios seedUsuarios;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @Transactional
    void criaOsTresPerfis() {
        assertThat(perfilRepository.findByNome(Perfil.PARTICIPANTE)).isPresent();
        assertThat(perfilRepository.findByNome(Perfil.ORGANIZADOR)).isPresent();
        assertThat(perfilRepository.findByNome(Perfil.ADMIN)).isPresent();
    }

    @Test
    @Transactional
    void criaUmUsuarioDeCadaPerfilComUmUnicoPerfil() {
        assertSoComPerfil(SeedUsuarios.EMAIL_ADMIN, Perfil.ADMIN);
        assertSoComPerfil(SeedUsuarios.EMAIL_ORGANIZADOR, Perfil.ORGANIZADOR);
        assertSoComPerfil(SeedUsuarios.EMAIL_PARTICIPANTE, Perfil.PARTICIPANTE);
    }

    @Test
    @Transactional
    void senhasDosUsuariosDeTesteFicamComBCrypt() {
        Usuario admin = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ADMIN).orElseThrow();

        assertThat(admin.getSenha()).startsWith("$2a$");
        assertThat(passwordEncoder.matches("admin123", admin.getSenha())).isTrue();
    }

    @Test
    @Transactional
    void criaDuasCategorias() {
        assertThat(categoriaRepository.findAll())
                .extracting("nome")
                .contains(SeedUsuarios.CATEGORIA_SEMANA, SeedUsuarios.CATEGORIA_CONGRESSO);
    }

    @Test
    @Transactional
    void rodarDeNovoNaoDuplicaNada() {
        long perfis = perfilRepository.count();
        long usuarios = usuarioRepository.count();
        long categorias = categoriaRepository.count();

        seedUsuarios.run();

        assertThat(perfilRepository.count()).isEqualTo(perfis);
        assertThat(usuarioRepository.count()).isEqualTo(usuarios);
        assertThat(categoriaRepository.count()).isEqualTo(categorias);
    }

    @Test
    void usuariosDoSeedConseguemFazerLogin() throws Exception {
        mockMvc.perform(formLogin("/login").user("email", SeedUsuarios.EMAIL_ADMIN).password("senha", "admin123"))
                .andExpect(authenticated().withRoles("ADMIN"));
        mockMvc.perform(formLogin("/login").user("email", SeedUsuarios.EMAIL_ORGANIZADOR).password("senha", "org123"))
                .andExpect(authenticated().withRoles("ORGANIZADOR"));
        mockMvc.perform(formLogin("/login").user("email", SeedUsuarios.EMAIL_PARTICIPANTE).password("senha", "part123"))
                .andExpect(authenticated().withRoles("PARTICIPANTE"));
    }

    private void assertSoComPerfil(String email, String nomePerfil) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        assertThat(usuario.isAtivo()).isTrue();
        assertThat(usuario.getPerfis()).extracting(Perfil::getNome).containsExactly(nomePerfil);
    }
}
