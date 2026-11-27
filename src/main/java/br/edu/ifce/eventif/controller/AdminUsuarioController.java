package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * RF04, tela 10: usuários. O administrador concede ou retira o perfil ORGANIZADOR.
 * As regras (substituição de perfil, ADMIN intocável) ficam no UsuarioService (RT01).
 */
@Controller
@RequestMapping("/admin/usuarios")
public class AdminUsuarioController {

    private static final String REDIRECT_LISTA = "redirect:/admin/usuarios";

    private final UsuarioService usuarioService;

    public AdminUsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("usuarios", usuarioService.listarTodos());
        return "admin/usuarios";
    }

    @PostMapping("/{id}/conceder-organizador")
    public String concederOrganizador(@PathVariable Long id, RedirectAttributes redirect) {
        return executar(redirect, () -> usuarioService.concederOrganizador(id),
                u -> "Perfil de organizador concedido a " + u.getNome() + ".");
    }

    @PostMapping("/{id}/retirar-organizador")
    public String retirarOrganizador(@PathVariable Long id, RedirectAttributes redirect) {
        return executar(redirect, () -> usuarioService.retirarOrganizador(id),
                u -> "Perfil de organizador retirado de " + u.getNome() + ".");
    }

    // RI03: sucesso ou erro de regra voltam para a lista como flash. 404 passa direto.
    private String executar(RedirectAttributes redirect, Supplier<Usuario> acao,
                            Function<Usuario, String> mensagem) {
        try {
            Usuario usuario = acao.get();
            // O perfil fica guardado na sessão de quem já está logado; a troca vale no próximo login.
            redirect.addFlashAttribute("sucesso", mensagem.apply(usuario) + " A mudança vale a partir do próximo login.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return REDIRECT_LISTA;
    }
}
