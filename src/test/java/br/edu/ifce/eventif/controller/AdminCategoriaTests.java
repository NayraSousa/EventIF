package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.config.SeedUsuarios;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da N4: RF03 (CRUD de categorias, tela 10) e a regra "categoria com eventos não pode ser excluída".
 * @Transactional desfaz os dados criados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminCategoriaTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void listaMostraAsCategoriasComOTotalDeEventos() throws Exception {
        Categoria comEvento = categoriaRepository.save(new Categoria("Categoria N4 com evento"));
        criarEvento(comEvento);

        mockMvc.perform(get("/admin/categorias").with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(SeedUsuarios.CATEGORIA_CONGRESSO)))
                .andExpect(content().string(containsString("Categoria N4 com evento")));

        assertThat(categoriaRepository.listarComTotalDeEventos())
                .filteredOn(c -> c.id().equals(comEvento.getId()))
                .singleElement()
                .satisfies(c -> assertThat(c.totalEventos()).isEqualTo(1L));
    }

    @Test
    void criaCategoriaComNomeSemEspacosNasPontas() throws Exception {
        mockMvc.perform(post("/admin/categorias").param("nome", "  Workshop N4  ").with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attribute("sucesso", "Categoria criada."));

        assertThat(categoriaRepository.existsByNomeIgnoreCase("Workshop N4")).isTrue();
    }

    @Test
    void nomeVazioMostraErroNoCampo() throws Exception {
        long antes = categoriaRepository.count();

        mockMvc.perform(post("/admin/categorias").param("nome", "   ").with(comoAdmin()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("categoriaForm", "nome"))
                .andExpect(content().string(containsString("Campo obrigatório.")));

        assertThat(categoriaRepository.count()).isEqualTo(antes);
    }

    @Test
    void nomeRepetidoComOutrasMaiusculasMostraErroNoCampo() throws Exception {
        long antes = categoriaRepository.count();

        mockMvc.perform(post("/admin/categorias").param("nome", "CONGRESSO").with(comoAdmin()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("categoriaForm", "nome"))
                .andExpect(content().string(containsString("Já existe uma categoria com este nome.")));

        assertThat(categoriaRepository.count()).isEqualTo(antes);
    }

    @Test
    void editaONomeDaCategoria() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Palestra N4"));

        mockMvc.perform(get("/admin/categorias/{id}/editar", categoria.getId()).with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Palestra N4\"")));

        mockMvc.perform(post("/admin/categorias/{id}", categoria.getId())
                        .param("nome", "Palestras N4").with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attribute("sucesso", "Categoria atualizada."));

        assertThat(categoriaRepository.findById(categoria.getId())).get()
                .extracting(Categoria::getNome).isEqualTo("Palestras N4");
    }

    @Test
    void salvarSemMudarONomeNaoContaComoRepetido() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Minicurso N4"));

        mockMvc.perform(post("/admin/categorias/{id}", categoria.getId())
                        .param("nome", "minicurso n4").with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/categorias"));
    }

    @Test
    void editarCategoriaQueNaoExisteDa404() throws Exception {
        mockMvc.perform(get("/admin/categorias/999999/editar").with(comoAdmin()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/admin/categorias/999999").param("nome", "").with(comoAdmin()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void excluiCategoriaSemEventos() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Sem eventos N4"));

        mockMvc.perform(post("/admin/categorias/{id}/excluir", categoria.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attribute("sucesso", "Categoria excluída."));

        assertThat(categoriaRepository.findById(categoria.getId())).isEmpty();
    }

    @Test
    void categoriaComEventosNaoEExcluida() throws Exception {
        Categoria categoria = categoriaRepository.save(new Categoria("Com eventos N4"));
        criarEvento(categoria);

        mockMvc.perform(post("/admin/categorias/{id}/excluir", categoria.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/categorias"))
                .andExpect(flash().attribute("erro", "Não é possível excluir uma categoria que possui eventos."));

        assertThat(categoriaRepository.findById(categoria.getId())).isPresent();
    }

    @Test
    void organizadorNaoGerenciaCategorias() throws Exception {
        mockMvc.perform(post("/admin/categorias").param("nome", "Invasão")
                        .with(user(SeedUsuarios.EMAIL_ORGANIZADOR).roles("ORGANIZADOR")).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(categoriaRepository.existsByNomeIgnoreCase("Invasão")).isFalse();
    }

    private RequestPostProcessor comoAdmin() {
        return user(SeedUsuarios.EMAIL_ADMIN).roles("ADMIN");
    }

    private void criarEvento(Categoria categoria) {
        LocalDate dia = LocalDate.of(2026, 12, 10);
        eventoRepository.save(new Evento("Evento N4", dia, dia, categoria,
                usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR).orElseThrow()));
    }
}
