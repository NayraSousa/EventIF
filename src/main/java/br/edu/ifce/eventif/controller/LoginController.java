package br.edu.ifce.eventif.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;

/**
 * RS01 e RF02: exibe a página de login própria.
 *
 * Só o GET fica aqui. O POST /login (conferir email e senha) e o POST /logout são tratados pelo
 * próprio Spring Security, configurado na SecurityConfig.
 */
@Controller
public class LoginController {

    @GetMapping("/login")
    public String login(Principal usuarioLogado) {
        // Quem já está logado não precisa ver o formulário de novo.
        if (usuarioLogado != null) {
            return "redirect:/";
        }
        return "login";
    }
}
