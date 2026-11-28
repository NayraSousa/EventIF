package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da J2 (RF09): home pública com eventos publicados, filtro por categoria e paginação.
 * O tamanho da página é 6 (padrão de eventif.home.tamanho-pagina).
 * @Transactional desfaz os dados criados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HomeTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private InscricaoRepository inscricaoRepository;

    private Categoria palestras;
    private Categoria oficinas;
    private Usuario organizador;

    @BeforeEach
    void preparar() {
        palestras = categoriaRepository.save(new Categoria("Palestras"));
        oficinas = categoriaRepository.save(new Categoria("Oficinas"));
        organizador = usuarioRepository.save(new Usuario("Org", "org-home@teste.com", "hash"));
    }

    @Test
    void visitanteVeSoEventosPublicados() throws Exception {
        criarEvento("Semana de Computação", palestras, StatusEvento.PUBLICADO, 1);
        criarEvento("Evento em rascunho", palestras, StatusEvento.RASCUNHO, 2);
        criarEvento("Evento encerrado", palestras, StatusEvento.ENCERRADO, 3);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semana de Computação")))
                .andExpect(content().string(not(containsString("Evento em rascunho"))))
                .andExpect(content().string(not(containsString("Evento encerrado"))));
    }

    @Test
    void cardMostraCategoriaLocalDatasELinkParaDetalhes() throws Exception {
        Evento evento = criarEvento("Hackathon", oficinas, StatusEvento.PUBLICADO, 1);
        evento.setLocal("Bloco Didático");
        evento.setDataInicio(LocalDate.of(2026, 12, 10));
        evento.setDataFim(LocalDate.of(2026, 12, 12));

        mockMvc.perform(get("/"))
                .andExpect(content().string(containsString("Oficinas")))
                .andExpect(content().string(containsString("Bloco Didático")))
                .andExpect(content().string(containsString("10/12/2026")))
                .andExpect(content().string(containsString("12/12/2026")))
                .andExpect(content().string(containsString("href=\"/eventos/" + evento.getId() + "\"")));
    }

    @Test
    void filtroPorCategoria() throws Exception {
        criarEvento("Palestra de IA", palestras, StatusEvento.PUBLICADO, 1);
        criarEvento("Oficina de Git", oficinas, StatusEvento.PUBLICADO, 2);

        mockMvc.perform(get("/").param("categoria", oficinas.getId().toString()))
                .andExpect(content().string(containsString("Oficina de Git")))
                .andExpect(content().string(not(containsString("Palestra de IA"))));
    }

    @Test
    void paginaTemSeisEventosEOFiltroSeguePelasPaginas() throws Exception {
        for (int i = 1; i <= 7; i++) {
            criarEvento("Oficina " + i + "º", oficinas, StatusEvento.PUBLICADO, i);
        }
        criarEvento("Palestra fora do filtro", palestras, StatusEvento.PUBLICADO, 1);

        String filtro = "categoria=" + oficinas.getId();

        // Página 1: os 6 primeiros por data; o link da próxima página leva a categoria junto.
        mockMvc.perform(get("/").param("categoria", oficinas.getId().toString()))
                .andExpect(content().string(containsString("Oficina 6º")))
                .andExpect(content().string(not(containsString("Oficina 7º"))))
                .andExpect(content().string(not(containsString("Palestra fora do filtro"))))
                .andExpect(content().string(containsString("/?page=1&amp;" + filtro)));

        // Página 2: só o sétimo, ainda filtrado.
        mockMvc.perform(get("/").param("page", "1").param("categoria", oficinas.getId().toString()))
                .andExpect(content().string(containsString("Oficina 7º")))
                .andExpect(content().string(not(containsString("Oficina 1º"))))
                .andExpect(content().string(not(containsString("Palestra fora do filtro"))));
    }

    @Test
    void semEventosMostraAviso() throws Exception {
        // O SeedEventos (J7) também roda nos testes e publica um evento: apaga tudo antes
        // (o @Transactional desfaz no fim). Inscrições primeiro, por causa da chave estrangeira.
        inscricaoRepository.deleteAll();
        eventoRepository.deleteAll();

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nenhum evento publicado")));
    }

    @Test
    void paginaNegativaViraAPrimeira() throws Exception {
        criarEvento("Semana de Computação", palestras, StatusEvento.PUBLICADO, 1);

        mockMvc.perform(get("/").param("page", "-3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semana de Computação")));
    }

    // diasAPartirDeHoje define a ordem na home (por data de início).
    private Evento criarEvento(String titulo, Categoria categoria, StatusEvento status, int diasAPartirDeHoje) {
        LocalDate inicio = LocalDate.now().plusDays(diasAPartirDeHoje);
        Evento evento = new Evento(titulo, inicio, inicio, categoria, organizador);
        evento.setStatus(status);
        return eventoRepository.save(evento);
    }
}
