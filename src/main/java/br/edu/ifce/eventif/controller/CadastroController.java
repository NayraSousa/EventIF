package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.CadastroForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * RF01: cadastro público de conta. Sem regra de negócio aqui (RT01): o controller só valida o
 * formulário, chama o service e escolhe a próxima página.
 */
@Controller
public class CadastroController {

    private final UsuarioService usuarioService;

    public CadastroController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping("/cadastro")
    public String formulario(Principal usuarioLogado, Model model) {
        if (usuarioLogado != null) {
            return "redirect:/";
        }
        model.addAttribute("cadastroForm", new CadastroForm());
        return "cadastro";
    }

    @PostMapping("/cadastro")
    public String cadastrar(@Valid @ModelAttribute("cadastroForm") CadastroForm form,
                            BindingResult erros,
                            RedirectAttributes redirect) {
        // RN01 junto com os erros de campo, para a pessoa ver tudo de uma vez. Só confere quando o
        // email em si é válido (vazio ou mal formado já tem a sua mensagem).
        if (!erros.hasFieldErrors("email") && usuarioService.emailEmUso(form.getEmail())) {
            erros.rejectValue("email", "email.duplicado", UsuarioService.MSG_EMAIL_DUPLICADO);
        }

        // RT03 e RI02: os erros voltam para a mesma página, ao lado de cada campo.
        if (erros.hasErrors()) {
            return "cadastro";
        }

        try {
            usuarioService.cadastrar(form.getNome(), form.getEmail(), form.getSenha());
        } catch (BusinessException e) {
            // RN01, caso raro: outra pessoa cadastrou o mesmo email entre a checagem acima e o INSERT.
            // Mostrado no campo email, sem redirect, para não perder o que a pessoa digitou.
            erros.rejectValue("email", "email.duplicado", e.getMessage());
            return "cadastro";
        }

        // RI03: mensagem de sucesso exibida na página de login pelo fragment "mensagens".
        redirect.addFlashAttribute("sucesso", "Conta criada com sucesso! Faça login.");
        return "redirect:/login";
    }
}
