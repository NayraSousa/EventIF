package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.service.EventoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * RF09, tela 1: página inicial pública com os eventos PUBLICADOS.
 *
 * Parâmetros da URL (os dois opcionais):
 *   page      número da página, começando em 0
 *   categoria id da categoria do filtro; sem ele, mostra todas
 *
 * O tamanho da página vem de eventif.home.tamanho-pagina (padrão 6).
 */
@Controller
public class HomeController {

    // Mais próximos primeiro; o id desempata para a ordem não mudar entre uma página e outra.
    private static final Sort ORDEM = Sort.by("dataInicio").ascending().and(Sort.by("id"));

    private final EventoService eventoService;
    private final int tamanhoPagina;

    public HomeController(EventoService eventoService,
                          @Value("${eventif.home.tamanho-pagina:6}") int tamanhoPagina) {
        this.eventoService = eventoService;
        this.tamanhoPagina = tamanhoPagina;
    }

    @GetMapping("/")
    public String index(@RequestParam(defaultValue = "0") int page,
                        @RequestParam(required = false) Long categoria,
                        Model model) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), tamanhoPagina, ORDEM);
        Page<Evento> eventos = eventoService.listarPublicados(categoria, pageable);

        model.addAttribute("eventos", eventos);
        model.addAttribute("categorias", eventoService.listarCategoriasDoFiltro());
        model.addAttribute("categoriaSelecionada", categoria);
        return "index";
    }
}
