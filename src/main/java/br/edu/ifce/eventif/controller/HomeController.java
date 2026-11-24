package br.edu.ifce.eventif.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * PROVISÓRIO (Fase 0): só mostra o layout funcionando. A tarefa J2 (Julia) troca por
 * a página inicial real, com eventos publicados, paginação e filtro por categoria (RF09).
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String index() {
        return "index";
    }
}
