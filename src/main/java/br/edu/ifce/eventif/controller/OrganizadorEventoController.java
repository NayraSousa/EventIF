package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.EventoForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.service.EventoService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Área do organizador: eventos (RF05, RF06), telas 6 (lista) e 7 (formulário).
 *
 * Sem regra de negócio aqui (RT01): o controller valida o formulário, chama o EventoService
 * e escolhe a próxima página. O acesso a /organizador/** já exige ROLE_ORGANIZADOR (SecurityConfig);
 * o "evento é deste organizador" (RS05) é conferido no service, em todo endpoint com {id}.
 *
 * AccessDeniedException NÃO é capturada aqui: ela precisa chegar ao Spring Security e virar 403.
 */
@Controller
@RequestMapping("/organizador/eventos")
public class OrganizadorEventoController {

    private static final String FORM = "organizador/eventos/form";
    private static final String REDIRECT_LISTA = "redirect:/organizador/eventos";

    private final EventoService eventoService;

    public OrganizadorEventoController(EventoService eventoService) {
        this.eventoService = eventoService;
    }

    // ---------- Tela 6: lista ----------

    @GetMapping
    public String listar(Principal principal, Model model) {
        model.addAttribute("eventos", eventoService.listarDoOrganizador(principal.getName()));
        // Para a lista decidir os botões Encerrar (a partir do último dia) e Cancelar (antes do início).
        model.addAttribute("hoje", LocalDate.now());
        model.addAttribute("agora", LocalDateTime.now());
        return "organizador/eventos/lista";
    }

    // ---------- Tela 7: novo ----------

    @GetMapping("/novo")
    public String novo(Model model) {
        return exibirForm(model, new EventoForm(), null);
    }

    @PostMapping
    public String criar(@Valid @ModelAttribute("eventoForm") EventoForm form,
                        BindingResult erros,
                        Principal principal,
                        Model model,
                        RedirectAttributes redirect) {
        // RT03: erros de campo voltam para a mesma página, ao lado de cada campo.
        if (erros.hasErrors()) {
            return exibirForm(model, form, null);
        }
        try {
            eventoService.criar(form, principal.getName());
        } catch (BusinessException e) {
            // RN02: mostrado no topo do formulário, sem redirect, para não perder o que foi digitado.
            erros.reject("regra", e.getMessage());
            return exibirForm(model, form, null);
        }
        redirect.addFlashAttribute("sucesso", "Evento salvo com sucesso.");
        return REDIRECT_LISTA;
    }

    // ---------- Tela 7: editar ----------

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Principal principal, Model model, RedirectAttributes redirect) {
        try {
            EventoForm form = EventoForm.de(eventoService.buscarParaEdicao(id, principal.getName()));
            return exibirForm(model, form, id);
        } catch (BusinessException e) {
            // Evento encerrado ou cancelado: volta para a lista com a mensagem.
            redirect.addFlashAttribute("erro", e.getMessage());
            return REDIRECT_LISTA;
        }
    }

    @PostMapping("/{id}")
    public String atualizar(@PathVariable Long id,
                            @Valid @ModelAttribute("eventoForm") EventoForm form,
                            BindingResult erros,
                            Principal principal,
                            Model model,
                            RedirectAttributes redirect) {
        // Antes de tudo, inclusive da validação dos campos: quem não é dono recebe 403 e
        // evento encerrado volta para a lista, nunca para o formulário.
        try {
            eventoService.buscarParaEdicao(id, principal.getName());
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return REDIRECT_LISTA;
        }
        if (erros.hasErrors()) {
            return exibirForm(model, form, id);
        }
        try {
            eventoService.atualizar(id, form, principal.getName());
        } catch (BusinessException e) {
            erros.reject("regra", e.getMessage());
            return exibirForm(model, form, id);
        }
        redirect.addFlashAttribute("sucesso", "Evento salvo com sucesso.");
        return REDIRECT_LISTA;
    }

    // ---------- Ações da lista (RF06 e excluir) ----------

    @PostMapping("/{id}/publicar")
    public String publicar(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        return executar(redirect, "Evento publicado.", () -> eventoService.publicar(id, principal.getName()));
    }

    @PostMapping("/{id}/encerrar")
    public String encerrar(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        return executar(redirect, "Evento encerrado.", () -> eventoService.encerrar(id, principal.getName()));
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        return executar(redirect, "Evento cancelado.", () -> eventoService.cancelar(id, principal.getName()));
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        return executar(redirect, "Evento excluído.", () -> eventoService.excluir(id, principal.getName()));
    }

    // RI03: sucesso ou erro de regra voltam para a lista como flash. 403 e 404 passam direto.
    private String executar(RedirectAttributes redirect, String sucesso, Runnable acao) {
        try {
            acao.run();
            redirect.addFlashAttribute("sucesso", sucesso);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return REDIRECT_LISTA;
    }

    // eventoId nulo = evento novo (o template decide a URL do POST e o título por ele).
    private String exibirForm(Model model, EventoForm form, Long eventoId) {
        model.addAttribute("eventoForm", form);
        model.addAttribute("eventoId", eventoId);
        model.addAttribute("categorias", eventoService.listarCategorias());
        return FORM;
    }
}
