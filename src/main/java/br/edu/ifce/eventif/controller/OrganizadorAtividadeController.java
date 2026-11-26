package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.dto.AtividadeForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.service.AtividadeService;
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

@Controller
@RequestMapping("/organizador")
public class OrganizadorAtividadeController {

    private static final String FORM = "organizador/atividades/form";

    private final AtividadeService atividadeService;
    private final EventoService eventoService;

    public OrganizadorAtividadeController(AtividadeService atividadeService, EventoService eventoService) {
        this.atividadeService = atividadeService;
        this.eventoService = eventoService;
    }

    @GetMapping("/eventos/{eventoId}/atividades")
    public String listar(@PathVariable Long eventoId, Principal principal, Model model) {
        Evento evento = eventoService.buscarDoOrganizador(eventoId, principal.getName());
        model.addAttribute("evento", evento);
        model.addAttribute("atividades", evento.getAtividades());
        model.addAttribute("inscritos", atividadeService.contarInscritos(evento.getAtividades()));
        return "organizador/atividades/lista";
    }

    @GetMapping("/eventos/{eventoId}/atividades/nova")
    public String nova(@PathVariable Long eventoId, Principal principal, Model model, RedirectAttributes redirect) {
        try {
            Evento evento = eventoService.buscarParaEdicao(eventoId, principal.getName());
            return exibirForm(model, new AtividadeForm(), evento, null);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return redirectLista(eventoId);
        }
    }

    @PostMapping("/eventos/{eventoId}/atividades")
    public String criar(@PathVariable Long eventoId,
                        @Valid @ModelAttribute("atividadeForm") AtividadeForm form,
                        BindingResult erros,
                        Principal principal,
                        Model model,
                        RedirectAttributes redirect) {
        Evento evento;
        try {
            evento = eventoService.buscarParaEdicao(eventoId, principal.getName());
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return redirectLista(eventoId);
        }
        if (erros.hasErrors()) {
            return exibirForm(model, form, evento, null);
        }
        try {
            atividadeService.criar(eventoId, form, principal.getName());
        } catch (BusinessException e) {
            erros.reject("regra", e.getMessage());
            return exibirForm(model, form, evento, null);
        }
        redirect.addFlashAttribute("sucesso", "Atividade salva com sucesso.");
        return redirectLista(eventoId);
    }

    @GetMapping("/atividades/{id}/editar")
    public String editar(@PathVariable Long id, Principal principal, Model model, RedirectAttributes redirect) {
        Atividade atividade = atividadeService.buscarDoOrganizador(id, principal.getName());
        try {
            atividadeService.buscarParaEdicao(id, principal.getName());
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return redirectLista(atividade.getEvento().getId());
        }
        return exibirForm(model, AtividadeForm.de(atividade), atividade.getEvento(), id);
    }

    @PostMapping("/atividades/{id}")
    public String atualizar(@PathVariable Long id,
                            @Valid @ModelAttribute("atividadeForm") AtividadeForm form,
                            BindingResult erros,
                            Principal principal,
                            Model model,
                            RedirectAttributes redirect) {
        Atividade atividade = atividadeService.buscarDoOrganizador(id, principal.getName());
        Evento evento = atividade.getEvento();
        try {
            atividadeService.buscarParaEdicao(id, principal.getName());
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return redirectLista(evento.getId());
        }
        if (erros.hasErrors()) {
            return exibirForm(model, form, evento, id);
        }
        try {
            atividadeService.atualizar(id, form, principal.getName());
        } catch (BusinessException e) {
            erros.reject("regra", e.getMessage());
            return exibirForm(model, form, evento, id);
        }
        redirect.addFlashAttribute("sucesso", "Atividade salva com sucesso.");
        return redirectLista(evento.getId());
    }

    @PostMapping("/atividades/{id}/excluir")
    public String excluir(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        Long eventoId = atividadeService.buscarDoOrganizador(id, principal.getName()).getEvento().getId();
        try {
            atividadeService.excluir(id, principal.getName());
            redirect.addFlashAttribute("sucesso", "Atividade excluída.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return redirectLista(eventoId);
    }

    private static String redirectLista(Long eventoId) {
        return "redirect:/organizador/eventos/" + eventoId + "/atividades";
    }

    private String exibirForm(Model model, AtividadeForm form, Evento evento, Long atividadeId) {
        model.addAttribute("atividadeForm", form);
        model.addAttribute("evento", evento);
        model.addAttribute("atividadeId", atividadeId);
        model.addAttribute("tipos", TipoAtividade.values());
        return FORM;
    }
}
