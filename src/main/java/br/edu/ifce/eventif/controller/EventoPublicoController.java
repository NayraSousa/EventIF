package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.service.InscricaoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.security.Principal;

/**
 * RF10, tela 2: detalhes de um evento publicado. Página pública (/eventos/** é permitAll, RS04).
 * O botão de inscrição envia para /inscricoes, que exige PARTICIPANTE.
 */
@Controller
public class EventoPublicoController {

    private final InscricaoService inscricaoService;

    public EventoPublicoController(InscricaoService inscricaoService) {
        this.inscricaoService = inscricaoService;
    }

    @GetMapping("/eventos/{id}")
    public String detalhe(@PathVariable Long id, Principal usuarioLogado, Model model) {
        String email = usuarioLogado == null ? null : usuarioLogado.getName();
        model.addAttribute("detalhe", inscricaoService.detalharEvento(id, email));
        return "eventos/detalhe";
    }
}
