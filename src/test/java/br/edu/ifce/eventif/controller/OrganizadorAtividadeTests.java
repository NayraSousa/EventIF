package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OrganizadorAtividadeTests {

    private static final String ANA = "ana-org@teste.com";
    private static final String BETO = "beto-org@teste.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private InscricaoRepository inscricaoRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private EntityManager entityManager;

    private Categoria categoria;
    private Usuario ana;
    private Usuario beto;

    @BeforeEach
    void preparar() {
        categoria = categoriaRepository.save(new Categoria("Categoria de teste"));
        ana = criarUsuario("Ana", ANA, Perfil.ORGANIZADOR);
        beto = criarUsuario("Beto", BETO, Perfil.ORGANIZADOR);
    }

    @Test
    void listaMostraAsAtividadesDoEventoComInscritosEVagas() throws Exception {
        Evento evento = criarEvento("Semana de Redes", ana, StatusEvento.PUBLICADO);
        Atividade atividade = criarAtividade(evento, "Palestra de abertura", 30);
        inscrever(atividade, "p1@teste.com");

        mockMvc.perform(get("/organizador/eventos/{id}/atividades", evento.getId()).with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semana de Redes")))
                .andExpect(content().string(containsString("Palestra de abertura")))
                .andExpect(content().string(containsString("1 / 30")))
                .andExpect(content().string(containsString("/organizador/eventos/" + evento.getId() + "/atividades/nova")));
    }

    @Test
    void listaDeEventosTemOBotaoAtividades() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);

        mockMvc.perform(get("/organizador/eventos").with(comoAna()))
                .andExpect(content().string(containsString("/organizador/eventos/" + evento.getId() + "/atividades")));
    }

    @Test
    void criaAtividadeNoEventoDaUrl() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);
        Evento doBeto = criarEvento("Evento do Beto", beto, StatusEvento.RASCUNHO);

        mockMvc.perform(get("/organizador/eventos/{id}/atividades/nova", evento.getId()).with(comoAna()))
                .andExpect(status().isOk());

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "titulo", "Minicurso de Spring", "eventoId", doBeto.getId().toString())
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos/" + evento.getId() + "/atividades"))
                .andExpect(flash().attribute("sucesso", "Atividade salva com sucesso."));

        List<Atividade> atividades = atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId());
        assertThat(atividades).hasSize(1);
        Atividade criada = atividades.getFirst();
        assertThat(criada.getTitulo()).isEqualTo("Minicurso de Spring");
        assertThat(criada.getTipo()).isEqualTo(TipoAtividade.MINICURSO);
        assertThat(criada.getInicio()).isEqualTo(LocalDateTime.of(2026, 12, 10, 9, 0));
        assertThat(criada.getVagas()).isEqualTo(30);
        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(doBeto.getId())).isEmpty();
    }

    @Test
    void camposInvalidosVoltamComMensagemNoCampo() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "titulo", " ", "ministrante", "", "vagas", "0", "cargaHoraria", "-1")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Campo obrigatório.")))
                .andExpect(content().string(containsString("Deve ser maior que zero.")));

        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).isEmpty();
    }

    @Test
    void textoEmCampoNumericoMostraMensagemEmPortugues() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "vagas", "abc", "cargaHoraria", "1.5", "inicio", "ontem")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Informe um número inteiro.")))
                .andExpect(content().string(containsString("Informe uma data e hora válidas.")))
                .andExpect(content().string(not(containsString("Failed to convert"))));

        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).isEmpty();
    }

    @Test
    void cargaHorariaAcimaDaDuracaoMostraMensagem() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);

        // O formulário padrão vai das 9:00 às 11:00.
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()), "cargaHoraria", "40")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("A carga horária não pode passar da duração da atividade (2h).")));

        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).isEmpty();
    }

    @Test
    void fimIgualOuAnteriorAoInicioERejeitado() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);
        String mensagem = "O fim da atividade deve ser posterior ao início.";

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "inicio", "2026-12-10T10:00", "fim", "2026-12-10T10:00")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(mensagem)));
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "inicio", "2026-12-10T10:00", "fim", "2026-12-10T09:00")
                        .with(comoAna()).with(csrf()))
                .andExpect(content().string(containsString(mensagem)));

        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).isEmpty();
    }

    @Test
    void atividadeForaDoPeriodoDoEventoERejeitada() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);
        String mensagem = "A atividade deve estar dentro do período do evento (10/12/2026 a 12/12/2026).";

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "inicio", "2026-12-09T23:00", "fim", "2026-12-10T10:00")
                        .with(comoAna()).with(csrf()))
                .andExpect(content().string(containsString(mensagem)));
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "inicio", "2026-12-12T23:00", "fim", "2026-12-13T01:00")
                        .with(comoAna()).with(csrf()))
                .andExpect(content().string(containsString(mensagem)));

        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).isEmpty();
    }

    @Test
    void atividadeNoPrimeiroENoUltimoDiaEAceita() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);

        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "inicio", "2026-12-10T00:00", "fim", "2026-12-10T01:00", "cargaHoraria", "1")
                        .with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Atividade salva com sucesso."));
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", evento.getId()),
                        "inicio", "2026-12-12T22:00", "fim", "2026-12-12T23:59")
                        .with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Atividade salva com sucesso."));

        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).hasSize(2);
    }

    @Test
    void editarAlteraOsDados() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.PUBLICADO);
        Atividade atividade = criarAtividade(evento, "Palestra antiga", 30);

        mockMvc.perform(get("/organizador/atividades/{id}/editar", atividade.getId()).with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Palestra antiga")))
                .andExpect(content().string(containsString("2026-12-10T09:00")));

        mockMvc.perform(formularioValido(post("/organizador/atividades/{id}", atividade.getId()),
                        "titulo", "Palestra nova", "tipo", "OFICINA", "vagas", "50")
                        .with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos/" + evento.getId() + "/atividades"))
                .andExpect(flash().attribute("sucesso", "Atividade salva com sucesso."));

        assertThat(atividade.getTitulo()).isEqualTo("Palestra nova");
        assertThat(atividade.getTipo()).isEqualTo(TipoAtividade.OFICINA);
        assertThat(atividade.getVagas()).isEqualTo(50);
    }

    @Test
    void naoReduzVagasAbaixoDoNumeroDeInscritos() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.PUBLICADO);
        Atividade atividade = criarAtividade(evento, "Oficina", 30);
        inscrever(atividade, "p1@teste.com");
        inscrever(atividade, "p2@teste.com");

        mockMvc.perform(formularioValido(post("/organizador/atividades/{id}", atividade.getId()), "vagas", "1")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("As vagas não podem ser menores que o número de inscritos (2).")));
        assertThat(atividade.getVagas()).isEqualTo(30);

        mockMvc.perform(formularioValido(post("/organizador/atividades/{id}", atividade.getId()), "vagas", "2")
                        .with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Atividade salva com sucesso."));
        assertThat(atividade.getVagas()).isEqualTo(2);
    }

    @Test
    void excluiAtividadeSemInscricoes() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.RASCUNHO);
        Atividade atividade = criarAtividade(evento, "Palestra", 30);

        mockMvc.perform(post("/organizador/atividades/{id}/excluir", atividade.getId()).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos/" + evento.getId() + "/atividades"))
                .andExpect(flash().attribute("sucesso", "Atividade excluída."));

        entityManager.flush();
        entityManager.clear();
        assertThat(atividadeRepository.findById(atividade.getId())).isEmpty();
    }

    @Test
    void eventoPublicadoNaoFicaSemAtividade() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.PUBLICADO);
        Atividade primeira = criarAtividade(evento, "Palestra", 30);
        Atividade segunda = criarAtividade(evento, "Oficina", 30);

        // Com duas, a primeira sai normalmente.
        mockMvc.perform(post("/organizador/atividades/{id}/excluir", primeira.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Atividade excluída."));
        // A última fica.
        mockMvc.perform(post("/organizador/atividades/{id}/excluir", segunda.getId()).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl("/organizador/eventos/" + evento.getId() + "/atividades"))
                .andExpect(flash().attribute("erro",
                        "Um evento publicado precisa ter pelo menos uma atividade. Cadastre outra antes de excluir esta."));

        entityManager.flush();
        entityManager.clear();
        assertThat(atividadeRepository.findById(primeira.getId())).isEmpty();
        assertThat(atividadeRepository.findById(segunda.getId())).isPresent();
    }

    @Test
    void naoExcluiAtividadeComInscricoes() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.PUBLICADO);
        Atividade atividade = criarAtividade(evento, "Palestra", 30);
        inscrever(atividade, "p1@teste.com");

        mockMvc.perform(post("/organizador/atividades/{id}/excluir", atividade.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", "Não é possível excluir uma atividade com inscrições."));

        entityManager.flush();
        entityManager.clear();
        assertThat(atividadeRepository.findById(atividade.getId())).isPresent();
    }

    @Test
    void eventoEncerradoNaoAceitaCriarEditarNemExcluir() throws Exception {
        Evento evento = criarEvento("Encerrado", ana, StatusEvento.ENCERRADO);
        Atividade atividade = criarAtividade(evento, "Palestra", 30);
        String mensagem = "Não é possível editar um evento encerrado.";
        String lista = "/organizador/eventos/" + evento.getId() + "/atividades";

        mockMvc.perform(get(lista).with(comoAna()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Palestra")))
                .andExpect(content().string(not(containsString(lista + "/nova"))))
                .andExpect(content().string(not(containsString("/organizador/atividades/" + atividade.getId() + "/editar"))));

        mockMvc.perform(get(lista + "/nova").with(comoAna()))
                .andExpect(redirectedUrl(lista))
                .andExpect(flash().attribute("erro", mensagem));
        mockMvc.perform(formularioValido(post(lista)).with(comoAna()).with(csrf()))
                .andExpect(redirectedUrl(lista))
                .andExpect(flash().attribute("erro", mensagem));
        mockMvc.perform(get("/organizador/atividades/{id}/editar", atividade.getId()).with(comoAna()))
                .andExpect(redirectedUrl(lista))
                .andExpect(flash().attribute("erro", mensagem));
        mockMvc.perform(post("/organizador/atividades/{id}", atividade.getId()).param("titulo", "")
                        .with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", mensagem));
        mockMvc.perform(post("/organizador/atividades/{id}/excluir", atividade.getId()).with(comoAna()).with(csrf()))
                .andExpect(flash().attribute("erro", mensagem));

        assertThat(atividade.getTitulo()).isEqualTo("Palestra");
        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(evento.getId())).hasSize(1);
    }

    @Test
    void eventoEAtividadeDeOutroOrganizadorDao403EmTodasAsRotas() throws Exception {
        Evento doBeto = criarEvento("Evento do Beto", beto, StatusEvento.RASCUNHO);
        Atividade atividadeDoBeto = criarAtividade(doBeto, "Atividade do Beto", 30);
        Long eventoId = doBeto.getId();
        Long id = atividadeDoBeto.getId();

        mockMvc.perform(get("/organizador/eventos/{id}/atividades", eventoId).with(comoAna()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/organizador/eventos/{id}/atividades/nova", eventoId).with(comoAna()))
                .andExpect(status().isForbidden());
        mockMvc.perform(formularioValido(post("/organizador/eventos/{id}/atividades", eventoId))
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizador/eventos/{id}/atividades", eventoId).param("titulo", "")
                        .with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/organizador/atividades/{id}/editar", id).with(comoAna()))
                .andExpect(status().isForbidden());
        mockMvc.perform(formularioValido(post("/organizador/atividades/{id}", id)).with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        // Mesmo com o formulário inválido, quem não é dono recebe 403 (e não a página do formulário).
        mockMvc.perform(post("/organizador/atividades/{id}", id).param("titulo", "").with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/organizador/atividades/{id}/excluir", id).with(comoAna()).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(atividadeDoBeto.getTitulo()).isEqualTo("Atividade do Beto");
        assertThat(atividadeRepository.findByEventoIdOrderByInicioAsc(eventoId)).hasSize(1);
    }

    @Test
    void participanteNaoAcessaAtividadesDoOrganizador() throws Exception {
        Evento evento = criarEvento("Evento", ana, StatusEvento.PUBLICADO);

        mockMvc.perform(get("/organizador/eventos/{id}/atividades", evento.getId())
                        .with(user("p@teste.com").roles("PARTICIPANTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void idInexistenteDa404() throws Exception {
        mockMvc.perform(get("/organizador/eventos/{id}/atividades", 999_999).with(comoAna()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/organizador/atividades/{id}/editar", 999_999).with(comoAna()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/organizador/atividades/{id}/excluir", 999_999).with(comoAna()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    private RequestPostProcessor comoAna() {
        return user(ANA).roles("ORGANIZADOR");
    }

    private MockHttpServletRequestBuilder formularioValido(MockHttpServletRequestBuilder requisicao,
                                                           String... sobrescrever) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("titulo", "Atividade de teste");
        campos.put("ministrante", "Prof. X");
        campos.put("tipo", "MINICURSO");
        campos.put("inicio", "2026-12-10T09:00");
        campos.put("fim", "2026-12-10T11:00");
        campos.put("vagas", "30");
        campos.put("cargaHoraria", "2");
        for (int i = 0; i < sobrescrever.length; i += 2) {
            campos.put(sobrescrever[i], sobrescrever[i + 1]);
        }
        campos.forEach(requisicao::param);
        return requisicao;
    }

    private Evento criarEvento(String titulo, Usuario organizador, StatusEvento status) {
        Evento evento = new Evento(titulo, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                categoria, organizador);
        evento.setStatus(status);
        return eventoRepository.save(evento);
    }

    private Atividade criarAtividade(Evento evento, String titulo, int vagas) {
        Atividade atividade = new Atividade(titulo, "Prof. X", TipoAtividade.PALESTRA,
                LocalDateTime.of(2026, 12, 10, 9, 0), LocalDateTime.of(2026, 12, 10, 10, 0), vagas, 1);
        evento.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }

    private void inscrever(Atividade atividade, String emailParticipante) {
        Usuario participante = criarUsuario("Participante", emailParticipante, Perfil.PARTICIPANTE);
        inscricaoRepository.save(new Inscricao(participante, atividade));
    }

    private Usuario criarUsuario(String nome, String email, String nomePerfil) {
        Perfil perfil = perfilRepository.findByNome(nomePerfil)
                .orElseGet(() -> perfilRepository.save(new Perfil(nomePerfil)));
        Usuario usuario = new Usuario(nome, email, "hash");
        usuario.getPerfis().add(perfil);
        return usuarioRepository.save(usuario);
    }
}
