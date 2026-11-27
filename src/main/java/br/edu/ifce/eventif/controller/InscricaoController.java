package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.service.InscricaoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * RF11, RF12 e RF13: inscrever, cancelar e "Minhas inscrições" (tela 4).
 *
 * /inscricoes/** exige ROLE_PARTICIPANTE (SecurityConfig). Sem regra de negócio aqui (RT01).
 * O usuário vem sempre do Principal, nunca de um parâmetro (RS06).
 * AccessDeniedException NÃO é capturada: precisa chegar ao Spring Security e virar 403.
 */
@Controller
@RequestMapping("/inscricoes")
public class InscricaoController {

    private static final String REDIRECT_LISTA = "redirect:/inscricoes";

    private final InscricaoService inscricaoService;

    public InscricaoController(InscricaoService inscricaoService) {
        this.inscricaoService = inscricaoService;
    }

    @GetMapping
    public String listar(Principal principal, Model model) {
        model.addAttribute("inscricoes", inscricaoService.listarDoUsuario(principal.getName()));
        return "inscricoes/lista";
    }

    @PostMapping
    public String inscrever(@RequestParam Long atividadeId, Principal principal, RedirectAttributes redirect) {
        try {
            inscricaoService.inscrever(principal.getName(), atividadeId);
            redirect.addFlashAttribute("sucesso", "Inscrição realizada com sucesso!");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        // RI03: volta para a página do evento, onde a mensagem aparece. Atividade inexistente volta à home.
        return inscricaoService.buscarEventoDaAtividade(atividadeId)
                .map(eventoId -> "redirect:/eventos/" + eventoId)
                .orElse("redirect:/");
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        try {
            inscricaoService.cancelar(principal.getName(), id);
            redirect.addFlashAttribute("sucesso", "Inscrição cancelada.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return REDIRECT_LISTA;
    }
}
