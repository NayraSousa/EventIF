package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.service.PresencaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

/**
 * Área do organizador: inscritos e presença de uma atividade (RF08), tela 9.
 *
 * Sem regra de negócio aqui (RT01). O dono do evento da atividade (RS05) é conferido no service.
 * AccessDeniedException NÃO é capturada: ela precisa chegar ao Spring Security e virar 403.
 */
@Controller
@RequestMapping("/organizador/atividades/{id}/inscritos")
public class OrganizadorPresencaController {

    private final PresencaService presencaService;

    public OrganizadorPresencaController(PresencaService presencaService) {
        this.presencaService = presencaService;
    }

    @GetMapping
    public String listar(@PathVariable Long id, Principal principal, Model model) {
        model.addAttribute("dados", presencaService.listarInscritos(id, principal.getName()));
        return "organizador/atividades/inscritos";
    }

    /**
     * Cada checkbox marcado envia um "presentes" com o id da inscrição. Nenhum marcado = parâmetro
     * ausente, por isso required = false (todos ficam ausentes).
     */
    @PostMapping
    public String registrar(@PathVariable Long id,
                            @RequestParam(name = "presentes", required = false) List<Long> presentes,
                            Principal principal,
                            RedirectAttributes redirect) {
        try {
            long total = presencaService.registrar(id, presentes, principal.getName());
            redirect.addFlashAttribute("sucesso", "Presença salva (" + total + (total == 1 ? " presente)." : " presentes)."));
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/organizador/atividades/" + id + "/inscritos";
    }
}
