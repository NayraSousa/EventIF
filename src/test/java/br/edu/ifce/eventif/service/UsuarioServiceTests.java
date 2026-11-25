package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Testes da N2: RF01 e RN01 no UsuarioService (casos da seção 9 do DIVISAO.md). */
@SpringBootTest
@Transactional
class UsuarioServiceTests {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void contaNovaNasceAtivaComParticipanteESenhaEmBCrypt() {
        Usuario usuario = usuarioService.cadastrar("Ana", "ana.n2@teste.com", "segredo123");

        assertThat(usuario.getId()).isNotNull();
        assertThat(usuario.isAtivo()).isTrue();
        assertThat(usuario.getPerfis()).extracting(Perfil::getNome).containsExactly(Perfil.PARTICIPANTE);
        assertThat(usuario.getSenha()).isNotEqualTo("segredo123");
        assertThat(passwordEncoder.matches("segredo123", usuario.getSenha())).isTrue();
    }

    @Test
    void emailENomeSaoNormalizados() {
        Usuario usuario = usuarioService.cadastrar("  Bia  ", "  Bia.N2@Teste.COM ", "segredo123");

        assertThat(usuario.getEmail()).isEqualTo("bia.n2@teste.com");
        assertThat(usuario.getNome()).isEqualTo("Bia");
    }

    @Test
    void rn01EmailJaCadastradoNaoCriaConta() {
        usuarioService.cadastrar("Caio", "caio.n2@teste.com", "segredo123");

        assertThatThrownBy(() -> usuarioService.cadastrar("Outro", "caio.n2@teste.com", "outrasenha"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Já existe uma conta com este e-mail.");
    }

    @Test
    void rn01MesmoEmailComMaiusculasEDuplicado() {
        usuarioService.cadastrar("Davi", "davi.n2@teste.com", "segredo123");

        assertThatThrownBy(() -> usuarioService.cadastrar("Davi", "DAVI.n2@Teste.com", "segredo123"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Já existe uma conta com este e-mail.");
    }
}
