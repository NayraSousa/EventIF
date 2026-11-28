package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.service.CertificadoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * RF14, tela 5: certificado de participação. /certificados/** exige ROLE_PARTICIPANTE (SecurityConfig).
 * A RN07 fica no CertificadoService (RT01); o participante vem da sessão, nunca da URL.
 */
@Controller
public class CertificadoController {

    private final CertificadoService certificadoService;

    public CertificadoController(CertificadoService certificadoService) {
        this.certificadoService = certificadoService;
    }

    @GetMapping("/certificados/{eventoId}")
    public String exibir(@PathVariable Long eventoId, Principal principal, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("certificado", certificadoService.gerar(principal.getName(), eventoId));
            return "certificados/certificado";
        } catch (BusinessException e) {
            // RN07: volta para "Minhas inscrições", onde fica o link do certificado, com a mensagem.
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/inscricoes";
        }
    }
}
