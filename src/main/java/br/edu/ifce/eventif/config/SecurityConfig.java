package br.edu.ifce.eventif.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;

import java.util.Map;

/**
 * Configuração do Spring Security (RS01, RS03, RS04).
 *
 * As regras de URL seguem a tabela 2.1 do DIVISAO.md. A ordem importa: o Spring usa a primeira
 * regra que casar com a URL, por isso as específicas vêm antes de anyRequest().
 *
 * Proteção por dono do registro (RS05 e RS06) NÃO fica aqui: é feita nos services, lançando
 * AccessDeniedException, que o Spring Security transforma em 403.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // RS03: senhas guardadas como hash BCrypt. O Spring usa este bean tanto para codificar
    // no cadastro quanto para conferir a senha no login.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // RS04: regras por URL
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/eventos/**", "/cadastro", "/login",
                        "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
                .requestMatchers("/organizador/**").hasRole("ORGANIZADOR")
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/inscricoes/**", "/certificados/**").hasRole("PARTICIPANTE")
                .anyRequest().authenticated())

            // RS01: login por formulário com página própria (LoginController + login.html)
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email")
                .passwordParameter("senha")
                // volta para a página que a pessoa tentou abrir; se não havia nenhuma, vai para "/"
                .defaultSuccessUrl("/")
                .failureHandler(falhaNoLogin())
                .permitAll())

            // Logout só por POST (o botão "Sair" do menu envia o token CSRF)
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll());

        // CSRF fica ligado (padrão). Todo form POST com th:action recebe o token automaticamente.
        // Acesso negado (403) é exibido pela página templates/error/403.html.
        return http.build();
    }

    // Conta desativada (ativo = false) mostra uma mensagem própria; qualquer outra falha
    // (email inexistente ou senha errada) mostra a mensagem genérica.
    private ExceptionMappingAuthenticationFailureHandler falhaNoLogin() {
        ExceptionMappingAuthenticationFailureHandler handler = new ExceptionMappingAuthenticationFailureHandler();
        handler.setExceptionMappings(Map.of(DisabledException.class.getName(), "/login?inativo"));
        handler.setDefaultFailureUrl("/login?erro");
        return handler;
    }
}
