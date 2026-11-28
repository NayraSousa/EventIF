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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da J6: RF14 e RN07 (certificado).
 *
 * Lia teve presença em duas das três atividades do congresso (encerrado) da organizadora Ana;
 * Rui se inscreveu mas faltou. @Transactional desfaz os dados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CertificadoTests {

    private static final String LIA = "lia-cert@teste.com";
    private static final String RUI = "rui-cert@teste.com";
    private static final String NINO = "nino-cert@teste.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private AtividadeRepository atividadeRepository;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PerfilRepository perfilRepository;

    private Evento evento;

    @BeforeEach
    void preparar() {
        Categoria categoria = categoriaRepository.save(new Categoria("Categoria de teste"));
        Usuario ana = criarUsuario("Ana Organizadora", "ana-cert@teste.com", Perfil.ORGANIZADOR);
        Usuario lia = criarUsuario("Lia Souza", LIA, Perfil.PARTICIPANTE);
        Usuario rui = criarUsuario("Rui Lima", RUI, Perfil.PARTICIPANTE);
        criarUsuario("Nino", NINO, Perfil.PARTICIPANTE);

        evento = new Evento("Congresso de Computação", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                categoria, ana);
        evento.setLocal("Auditório Central");
        evento = eventoRepository.save(evento);

        Atividade abertura = criarAtividade("Palestra de abertura", 10, 9, 2);
        Atividade oficina = criarAtividade("Oficina de Spring", 11, 14, 4);
        Atividade mesa = criarAtividade("Mesa redonda de IA", 12, 9, 3);

        inscrever(lia, abertura, true);
        inscrever(lia, oficina, true);
        inscrever(lia, mesa, false);   // inscrita, mas faltou: não entra no certificado
        inscrever(rui, abertura, false);

        evento.setStatus(StatusEvento.ENCERRADO);
    }

    @Test
    void mostraSoAsAtividadesComPresencaEOTotalDeHoras() throws Exception {
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(como(LIA)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lia Souza")))
                .andExpect(content().string(containsString("Congresso de Computação")))
                .andExpect(content().string(containsString("Auditório Central")))
                .andExpect(content().string(containsString("Palestra de abertura")))
                .andExpect(content().string(containsString("Oficina de Spring")))
                .andExpect(content().string(not(containsString("Mesa redonda de IA"))))
                .andExpect(content().string(containsString("6 horas")))
                .andExpect(content().string(containsString("Ana Organizadora")));
    }

    @Test
    void temBotaoImprimirEEstiloDeImpressao() throws Exception {
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(como(LIA)))
                .andExpect(content().string(containsString("window.print()")))
                .andExpect(content().string(containsString("@media print")));
    }

    @Test
    void inscritoSemPresencaNaoTemCertificado() throws Exception {
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(como(RUI)))
                .andExpect(redirectedUrl("/inscricoes"))
                .andExpect(flash().attribute("erro", "Você não tem presença registrada neste evento."));
    }

    @Test
    void quemNemSeInscreveuNaoTemCertificado() throws Exception {
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(como(NINO)))
                .andExpect(redirectedUrl("/inscricoes"))
                .andExpect(flash().attribute("erro", "Você não tem presença registrada neste evento."));
    }

    @Test
    void eventoQueNaoFoiEncerradoNaoTemCertificado() throws Exception {
        String mensagem = "O certificado só fica disponível após o encerramento do evento.";

        evento.setStatus(StatusEvento.PUBLICADO);
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(como(LIA)))
                .andExpect(redirectedUrl("/inscricoes"))
                .andExpect(flash().attribute("erro", mensagem));

        evento.setStatus(StatusEvento.RASCUNHO);
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(como(LIA)))
                .andExpect(flash().attribute("erro", mensagem));
    }

    @Test
    void eventoInexistenteDa404() throws Exception {
        mockMvc.perform(get("/certificados/{id}", 999_999).with(como(LIA)))
                .andExpect(status().isNotFound());
    }

    @Test
    void soParticipanteAcessaCertificados() throws Exception {
        mockMvc.perform(get("/certificados/{id}", evento.getId()).with(user("ana-cert@teste.com").roles("ORGANIZADOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/certificados/{id}", evento.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void minhasInscricoesLevaAoCertificado() throws Exception {
        mockMvc.perform(get("/inscricoes").with(como(LIA)))
                .andExpect(content().string(containsString("/certificados/" + evento.getId())));
    }

    // ---------- auxiliares ----------

    private RequestPostProcessor como(String email) {
        return user(email).roles("PARTICIPANTE");
    }

    private Atividade criarAtividade(String titulo, int dia, int hora, int cargaHoraria) {
        Atividade atividade = new Atividade(titulo, "Prof. X", TipoAtividade.PALESTRA,
                LocalDateTime.of(2026, 12, dia, hora, 0), LocalDateTime.of(2026, 12, dia, hora + 2, 0), 30, cargaHoraria);
        evento.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }

    private void inscrever(Usuario usuario, Atividade atividade, boolean presente) {
        Inscricao inscricao = new Inscricao(usuario, atividade);
        inscricao.setPresente(presente);
        inscricaoRepository.save(inscricao);
    }

    private Usuario criarUsuario(String nome, String email, String nomePerfil) {
        Perfil perfil = perfilRepository.findByNome(nomePerfil)
                .orElseGet(() -> perfilRepository.save(new Perfil(nomePerfil)));
        Usuario usuario = new Usuario(nome, email, "hash");
        usuario.getPerfis().add(perfil);
        return usuarioRepository.save(usuario);
    }
}
