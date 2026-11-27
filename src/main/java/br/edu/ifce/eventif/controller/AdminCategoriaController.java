package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.CategoriaForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.service.CategoriaService;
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

/**
 * RF03, tela 10: categorias. Uma página só, com a tabela e o formulário (novo ou edição).
 *
 * Sem regra de negócio aqui (RT01): o controller valida o formulário, chama o CategoriaService
 * e escolhe a próxima página. O acesso a /admin/** já exige ROLE_ADMIN (SecurityConfig).
 */
@Controller
@RequestMapping("/admin/categorias")
public class AdminCategoriaController {

    private static final String PAGINA = "admin/categorias";
    private static final String REDIRECT_LISTA = "redirect:/admin/categorias";

    private final CategoriaService categoriaService;

    public AdminCategoriaController(CategoriaService categoriaService) {
        this.categoriaService = categoriaService;
    }

    @GetMapping
    public String listar(Model model) {
        return exibir(model, new CategoriaForm(), null);
    }

    @PostMapping
    public String criar(@Valid @ModelAttribute("categoriaForm") CategoriaForm form,
                        BindingResult erros,
                        Model model,
                        RedirectAttributes redirect) {
        if (erros.hasErrors()) {
            return exibir(model, form, null);
        }
        try {
            categoriaService.criar(form.getNome());
        } catch (BusinessException e) {
            // Nome repetido: mostrado no campo, sem redirect, para não perder o que foi digitado.
            erros.rejectValue("nome", "nome.repetido", e.getMessage());
            return exibir(model, form, null);
        }
        redirect.addFlashAttribute("sucesso", "Categoria criada.");
        return REDIRECT_LISTA;
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        return exibir(model, CategoriaForm.de(categoriaService.buscar(id)), id);
    }

    @PostMapping("/{id}")
    public String atualizar(@PathVariable Long id,
                            @Valid @ModelAttribute("categoriaForm") CategoriaForm form,
                            BindingResult erros,
                            Model model,
                            RedirectAttributes redirect) {
        if (erros.hasErrors()) {
            categoriaService.buscar(id);   // id inexistente dá 404 mesmo com o formulário inválido
            return exibir(model, form, id);
        }
        try {
            categoriaService.atualizar(id, form.getNome());
        } catch (BusinessException e) {
            erros.rejectValue("nome", "nome.repetido", e.getMessage());
            return exibir(model, form, id);
        }
        redirect.addFlashAttribute("sucesso", "Categoria atualizada.");
        return REDIRECT_LISTA;
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            categoriaService.excluir(id);
            redirect.addFlashAttribute("sucesso", "Categoria excluída.");
        } catch (BusinessException e) {
            // RI03: categoria com eventos volta para a lista com a mensagem.
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return REDIRECT_LISTA;
    }

    // categoriaId nulo = formulário de nova categoria (o template decide a URL do POST e o título por ele).
    private String exibir(Model model, CategoriaForm form, Long categoriaId) {
        model.addAttribute("categorias", categoriaService.listar());
        model.addAttribute("categoriaForm", form);
        model.addAttribute("categoriaId", categoriaId);
        return PAGINA;
    }
}
