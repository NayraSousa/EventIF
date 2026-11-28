package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.config.SeedUsuarios;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.AtividadeRepository;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import br.edu.ifce.eventif.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

/**
 * Testes da N7 (EX02): a mesma pessoa não se inscreve em duas atividades com horários que se cruzam.
 *
 * Todos os horários partem de AMANHA às 10:00. A "palestra" (10:00 às 12:00) é a atividade em que
 * a Lia já está inscrita; cada teste tenta outra atividade contra ela.
 * @Transactional desfaz os dados criados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ConflitoHorarioTests {

    private static final String LIA = "lia.n7@teste.com";
    private static final LocalDateTime AS_10H = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private AtividadeRepository atividadeRepository;
    @Autowired private InscricaoRepository inscricaoRepository;

    private Usuario lia;
    private Evento evento;
    private Atividade palestra;

    @BeforeEach
    void preparar() {
        lia = usuarioService.cadastrar("Lia", LIA, "segredo123");
        evento = criarEvento("Semana N7");
        palestra = criarAtividade(evento, "Palestra das 10h", AS_10H, AS_10H.plusHours(2));
        inscricaoRepository.save(new Inscricao(lia, palestra));
    }

    @Test
    void conflitoNoMesmoEventoERecusadoComAAtividadeNaMensagem() throws Exception {
        Atividade oficina = criarAtividade(evento, "Oficina das 11h", AS_10H.plusHours(1), AS_10H.plusHours(3));

        inscrever(oficina).andExpect(flash().attribute("erro",
                "Você já está inscrito em \"Palestra das 10h\" (" + DATA_HORA.format(AS_10H)
                        + " às 12:00), que tem horário em conflito com esta atividade."));

        assertThat(inscricaoRepository.existsByUsuarioIdAndAtividadeId(lia.getId(), oficina.getId())).isFalse();
    }

    @Test
    void atividadeQueTerminaEmOutroDiaMostraADataDoFimNaMensagem() throws Exception {
        evento.setDataFim(AS_10H.toLocalDate().plusDays(1));   // evento de dois dias, para a imersão caber nele (RN02)
        Atividade imersao = criarAtividade(evento, "Imersão", AS_10H.minusHours(1), AS_10H.plusDays(1));
        inscricaoRepository.deleteAll(inscricaoRepository.findByUsuarioEmail(LIA));
        inscricaoRepository.save(new Inscricao(lia, imersao));

        inscrever(palestra).andExpect(flash().attribute("erro", containsString(
                "(" + DATA_HORA.format(AS_10H.minusHours(1)) + " às " + DATA_HORA.format(AS_10H.plusDays(1)) + ")")));
    }

    @Test
    void conflitoComAtividadeDeOutroEventoTambemERecusado() throws Exception {
        Evento outro = criarEvento("Congresso N7");
        Atividade mesa = criarAtividade(outro, "Mesa-redonda", AS_10H.plusMinutes(30), AS_10H.plusMinutes(90));

        inscrever(mesa).andExpect(flash().attribute("erro", containsString("\"Palestra das 10h\"")));
    }

    @Test
    void atividadeDentroDoHorarioDeOutraConflita() throws Exception {
        Atividade curta = criarAtividade(evento, "Intervalo técnico", AS_10H.plusMinutes(15), AS_10H.plusMinutes(45));

        inscrever(curta).andExpect(flash().attribute("erro", containsString("conflito")));
    }

    @Test
    void mesmoHorarioExatoConflita() throws Exception {
        Atividade gemea = criarAtividade(evento, "Sala B", AS_10H, AS_10H.plusHours(2));

        inscrever(gemea).andExpect(flash().attribute("erro", containsString("conflito")));
    }

    @Test
    void horariosQueSoEncostamSaoPermitidos() throws Exception {
        Atividade depois = criarAtividade(evento, "Oficina do meio-dia", AS_10H.plusHours(2), AS_10H.plusHours(4));
        Atividade antes = criarAtividade(evento, "Café às 8h", AS_10H.minusHours(2), AS_10H);

        inscrever(depois).andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
        inscrever(antes).andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    @Test
    void depoisDeCancelarOConflitoDeixaDeExistir() throws Exception {
        Atividade oficina = criarAtividade(evento, "Oficina das 11h", AS_10H.plusHours(1), AS_10H.plusHours(3));
        Inscricao naPalestra = inscricaoRepository.findByUsuarioEmail(LIA).getFirst();

        mockMvc.perform(post("/inscricoes/{id}/cancelar", naPalestra.getId()).with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Inscrição cancelada."));

        inscrever(oficina).andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    @Test
    void inscricaoEmEventoEncerradoNaoOcupaAAgenda() throws Exception {
        // O organizador encerrou o evento da palestra antes da hora: ela não vai acontecer.
        evento.setStatus(StatusEvento.ENCERRADO);
        Evento outro = criarEvento("Congresso N7");
        Atividade mesa = criarAtividade(outro, "Mesa-redonda", AS_10H.plusMinutes(30), AS_10H.plusMinutes(90));

        mockMvc.perform(get("/eventos/{id}", outro.getId()).with(comoLia()))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Horário em conflito com"))));
        inscrever(mesa).andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    @Test
    void outraPessoaNaoEAfetadaPelosHorariosDaLia() throws Exception {
        Atividade oficina = criarAtividade(evento, "Oficina das 11h", AS_10H.plusHours(1), AS_10H.plusHours(3));
        usuarioService.cadastrar("Rui", "rui.n7@teste.com", "segredo123");

        mockMvc.perform(post("/inscricoes").param("atividadeId", oficina.getId().toString())
                        .with(user("rui.n7@teste.com").roles("PARTICIPANTE")).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    @Test
    void paginaDoEventoAvisaOConflitoEEscondeOBotao() throws Exception {
        criarAtividade(evento, "Oficina das 11h", AS_10H.plusHours(1), AS_10H.plusHours(3));
        criarAtividade(evento, "Oficina da tarde", AS_10H.plusHours(5), AS_10H.plusHours(6));

        String pagina = mockMvc.perform(get("/eventos/{id}", evento.getId()).with(comoLia()))
                .andExpect(content().string(containsString("Horário em conflito com")))
                .andReturn().getResponse().getContentAsString();

        // A palestra (inscrito) e a oficina das 11h (conflito) não têm botão; só a oficina da tarde tem.
        assertThat(pagina.split("Inscrever-se", -1)).hasSize(2);
    }

    private ResultActions inscrever(Atividade atividade) throws Exception {
        return mockMvc.perform(post("/inscricoes").param("atividadeId", atividade.getId().toString())
                .with(comoLia()).with(csrf()));
    }

    private RequestPostProcessor comoLia() {
        return user(LIA).roles("PARTICIPANTE");
    }

    private Evento criarEvento(String titulo) {
        Evento novo = new Evento(titulo, AS_10H.toLocalDate(), AS_10H.toLocalDate(),
                categoriaRepository.findAll().getFirst(),
                usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR).orElseThrow());
        novo.setStatus(StatusEvento.PUBLICADO);
        return eventoRepository.save(novo);
    }

    private Atividade criarAtividade(Evento dono, String titulo, LocalDateTime inicio, LocalDateTime fim) {
        Atividade atividade = new Atividade(titulo, "Prof. N7", TipoAtividade.OFICINA, inicio, fim, 20, 2);
        dono.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }
}
