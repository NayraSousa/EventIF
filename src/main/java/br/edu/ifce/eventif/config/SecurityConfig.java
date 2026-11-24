package br.edu.ifce.eventif.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * PROVISÓRIO (Fase 0): libera todas as rotas para o projeto subir e dar para trabalhar nas telas
 * públicas. Sem esta classe, o Spring Security trancaria tudo com uma senha aleatória.
 *
 * A tarefa N1 (Nayra) substitui isto pelas regras reais (RS01 a RS04): login próprio, perfis e
 * proteção por URL. NÃO ENTREGAR assim.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
