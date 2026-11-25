package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UsuarioService {

    static final String MSG_EMAIL_DUPLICADO = "Já existe uma conta com este e-mail.";

    private final UsuarioRepository usuarioRepository;
    private final PerfilRepository perfilRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PerfilRepository perfilRepository,
                          PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.perfilRepository = perfilRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * RF01: cadastro público. Toda conta nova nasce ativa e com ROLE_PARTICIPANTE.
     * RN01: o email é único; repetido lança BusinessException.
     */
    @Transactional
    public Usuario cadastrar(String nome, String email, String senha) {
        String emailNormalizado = normalizarEmail(email);

        // RN01, caso comum: o email já existe.
        if (usuarioRepository.existsByEmail(emailNormalizado)) {
            throw new BusinessException(MSG_EMAIL_DUPLICADO);
        }

        // O perfil é criado pelo SeedUsuarios na subida da aplicação.
        Perfil participante = perfilRepository.findByNome(Perfil.PARTICIPANTE)
                .orElseThrow(() -> new IllegalStateException("Perfil " + Perfil.PARTICIPANTE + " não existe"));

        // RS03: a senha vai para o banco como hash BCrypt.
        Usuario usuario = new Usuario(nome.trim(), emailNormalizado, passwordEncoder.encode(senha));
        usuario.getPerfis().add(participante);

        try {
            // saveAndFlush manda o INSERT agora, para a restrição unique do banco falhar aqui dentro.
            return usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // RN01, caso raro: duas pessoas cadastraram o mesmo email ao mesmo tempo e as duas
            // passaram pelo existsByEmail. O banco barra a segunda, e ela vê a mesma mensagem.
            throw new BusinessException(MSG_EMAIL_DUPLICADO);
        }
    }

    /**
     * Decisão 3 da seção 9 do DIVISAO.md: email sem espaços e em minúsculas.
     * Usado no cadastro e no login (UsuarioDetailsService), para os dois compararem igual.
     */
    public static String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
