package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * RS02: carrega o usuário do banco pelo email para o Spring Security.
 *
 * O Spring chama este método no login, com o que foi digitado no campo "email". Depois ele
 * mesmo confere a senha com o PasswordEncoder (BCrypt) e verifica se a conta está ativa.
 */
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // Decisão 3 da seção 9: email sem espaços e em minúsculas, igual ao que o cadastro grava.
        String emailNormalizado = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);

        Usuario usuario = usuarioRepository.findByEmail(emailNormalizado)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));

        // Cada perfil vira uma authority (ex.: "ROLE_ORGANIZADOR"). É isso que hasRole('ORGANIZADOR')
        // na SecurityConfig e sec:authorize nos templates comparam.
        List<SimpleGrantedAuthority> authorities = usuario.getPerfis().stream()
                .map(perfil -> new SimpleGrantedAuthority(perfil.getNome()))
                .toList();

        return User.withUsername(usuario.getEmail())
                .password(usuario.getSenha())
                .authorities(authorities)
                .disabled(!usuario.isAtivo())   // ativo = false: o login é recusado com DisabledException
                .build();
    }
}
