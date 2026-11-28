package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.config.SeedUsuarios;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da N5: RF10 a RF13, RN03 a RN06 e RS06 (casos da seção 9 do DIVISAO.md).
 *
 * "Lia" e "Rui" são dois participantes; cada teste age como Lia. As inscrições de Rui servem para
 * conferir o RS06. As datas são relativas a agora, para os testes não vencerem com o tempo.
 * @Transactional desfaz os dados criados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InscricaoTests {

    private static final String LIA = "lia.n5@teste.com";
    private static final String RUI = "rui.n5@teste.com";
    private static final LocalDateTime AMANHA = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0).withSecond(0).withNano(0);

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private AtividadeRepository atividadeRepository;
    @Autowired private InscricaoRepository inscricaoRepository;

    private Usuario lia;
    private Usuario rui;
    private Evento evento;
    private Atividade palestra;

    @BeforeEach
    void preparar() {
        lia = usuarioService.cadastrar("Lia", LIA, "segredo123");
        rui = usuarioService.cadastrar("Rui", RUI, "segredo123");
        evento = criarEvento("Semana N5", StatusEvento.PUBLICADO);
        palestra = criarAtividade(evento, "Palestra de abertura", AMANHA, 30);
    }

    // ---------- RF10: detalhes do evento ----------

    @Test
    void visitanteVeOEventoPublicadoComVagasEConviteParaEntrar() throws Exception {
        inscrever(rui, palestra);

        mockMvc.perform(get("/eventos/{id}", evento.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semana N5")))
                .andExpect(content().string(containsString("Palestra de abertura")))
                .andExpect(content().string(containsString("29 vagas restantes")))
                .andExpect(content().string(containsString("para se inscrever")))
                .andExpect(content().string(not(containsString("Inscrever-se"))));
    }

    @Test
    void eventoQueNaoEstaPublicadoDa404() throws Exception {
        Evento rascunho = criarEvento("Rascunho N5", StatusEvento.RASCUNHO);
        Evento encerrado = criarEvento("Encerrado N5", StatusEvento.ENCERRADO);

        mockMvc.perform(get("/eventos/{id}", rascunho.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/eventos/{id}", encerrado.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/eventos/999999")).andExpect(status().isNotFound());
    }

    @Test
    void soParticipanteVeOBotaoDeInscricao() throws Exception {
        mockMvc.perform(get("/eventos/{id}", evento.getId()).with(comoLia()))
                .andExpect(content().string(containsString("Inscrever-se")));

        mockMvc.perform(get("/eventos/{id}", evento.getId())
                        .with(user(SeedUsuarios.EMAIL_ORGANIZADOR).roles("ORGANIZADOR")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Inscrever-se"))));
    }

    @Test
    void atividadeEsgotadaOuJaComecadaNaoTemBotao() throws Exception {
        palestra.setVagas(1);
        inscrever(rui, palestra);
        criarAtividade(evento, "Oficina em andamento", LocalDateTime.now().minusMinutes(30), 10);

        mockMvc.perform(get("/eventos/{id}", evento.getId()).with(comoLia()))
                .andExpect(content().string(containsString("Vagas esgotadas")))
                .andExpect(content().string(containsString("Inscrições encerradas")))
                .andExpect(content().string(not(containsString("Inscrever-se"))));
    }

    // ---------- RF11: inscrever ----------

    @Test
    void inscricaoValidaVoltaParaOEventoEOcupaUmaVaga() throws Exception {
        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/eventos/" + evento.getId()))
                .andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));

        assertThat(inscricaoRepository.existsByUsuarioIdAndAtividadeId(lia.getId(), palestra.getId())).isTrue();

        mockMvc.perform(get("/eventos/{id}", evento.getId()).with(comoLia()))
                .andExpect(content().string(containsString("Você está inscrito")))
                .andExpect(content().string(containsString("29 vagas restantes")));
    }

    @Test
    void rn03EventoEmRascunhoNaoAceitaInscricao() throws Exception {
        Evento rascunho = criarEvento("Rascunho N5", StatusEvento.RASCUNHO);
        Atividade atividade = criarAtividade(rascunho, "Atividade do rascunho", AMANHA, 10);

        // Volta para a home: a página de um evento em rascunho dá 404, e a mensagem se perderia.
        mockMvc.perform(post("/inscricoes").param("atividadeId", atividade.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("erro", "Este evento não está aberto para inscrições."));

        assertThat(inscricaoRepository.countByAtividadeId(atividade.getId())).isZero();
    }

    @Test
    void rn03EventoEncerradoNaoAceitaInscricao() throws Exception {
        evento.setStatus(StatusEvento.ENCERRADO);

        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("erro", "Este evento não está aberto para inscrições."));
    }

    @Test
    void atividadeQueNaoExisteVoltaParaAHomeComMensagem() throws Exception {
        mockMvc.perform(post("/inscricoes").param("atividadeId", "999999").with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("erro", "Atividade não encontrada."));
    }

    @Test
    void rn04InscricaoDuplicadaERecusada() throws Exception {
        inscrever(lia, palestra);

        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("erro", "Você já está inscrito nesta atividade."));

        assertThat(inscricaoRepository.countByAtividadeId(palestra.getId())).isEqualTo(1);
    }

    @Test
    void rn05SemVagaNaoInscreve() throws Exception {
        palestra.setVagas(1);
        inscrever(rui, palestra);

        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("erro", "Vagas esgotadas para esta atividade."));

        assertThat(inscricaoRepository.existsByUsuarioIdAndAtividadeId(lia.getId(), palestra.getId())).isFalse();
    }

    @Test
    void atividadeQueJaComecouNaoAceitaInscricao() throws Exception {
        Atividade emAndamento = criarAtividade(evento, "Em andamento", LocalDateTime.now().minusMinutes(5), 10);

        mockMvc.perform(post("/inscricoes").param("atividadeId", emAndamento.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("erro", "Esta atividade já começou; as inscrições estão encerradas."));
    }

    @Test
    void soParticipanteSeInscreve() throws Exception {
        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString())
                        .with(user(SeedUsuarios.EMAIL_ORGANIZADOR).roles("ORGANIZADOR")).with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString()).with(csrf()))
                .andExpect(redirectedUrlPattern("**/login"));

        assertThat(inscricaoRepository.countByAtividadeId(palestra.getId())).isZero();
    }

    // ---------- RF12: cancelar ----------

    @Test
    void cancelarApagaAInscricaoEPermiteSeInscreverDeNovo() throws Exception {
        Inscricao inscricao = inscrever(lia, palestra);

        mockMvc.perform(post("/inscricoes/{id}/cancelar", inscricao.getId()).with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/inscricoes"))
                .andExpect(flash().attribute("sucesso", "Inscrição cancelada."));
        assertThat(inscricaoRepository.findById(inscricao.getId())).isEmpty();

        // Decisão 2 da seção 9: depois de cancelar, a pessoa pode se inscrever de novo.
        mockMvc.perform(post("/inscricoes").param("atividadeId", palestra.getId().toString()).with(comoLia()).with(csrf()))
                .andExpect(flash().attribute("sucesso", "Inscrição realizada com sucesso!"));
    }

    @Test
    void rn06NaoCancelaDepoisDoInicio() throws Exception {
        Atividade emAndamento = criarAtividade(evento, "Em andamento", LocalDateTime.now().minusMinutes(5), 10);
        Inscricao inscricao = inscrever(lia, emAndamento);

        mockMvc.perform(post("/inscricoes/{id}/cancelar", inscricao.getId()).with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/inscricoes"))
                .andExpect(flash().attribute("erro", "Não é possível cancelar: a atividade já começou."));

        assertThat(inscricaoRepository.findById(inscricao.getId())).isPresent();
    }

    @Test
    void eventoEncerradoNaoDeixaCancelarMesmoAntesDoInicio() throws Exception {
        // Cenário da demonstração: evento futuro, presença marcada e evento encerrado antes das datas.
        Inscricao inscricao = inscrever(lia, palestra);
        inscricao.setPresente(true);
        evento.setStatus(StatusEvento.ENCERRADO);

        mockMvc.perform(get("/inscricoes").with(comoLia()))
                .andExpect(content().string(not(containsString("/cancelar"))));

        mockMvc.perform(post("/inscricoes/{id}/cancelar", inscricao.getId()).with(comoLia()).with(csrf()))
                .andExpect(redirectedUrl("/inscricoes"))
                .andExpect(flash().attribute("erro", "Não é possível cancelar: o evento já foi encerrado."));

        assertThat(inscricaoRepository.findById(inscricao.getId())).isPresent();
    }

    @Test
    void rs06InscricaoDeOutraPessoaDa403() throws Exception {
        Inscricao doRui = inscrever(rui, palestra);

        mockMvc.perform(post("/inscricoes/{id}/cancelar", doRui.getId()).with(comoLia()).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(inscricaoRepository.findById(doRui.getId())).isPresent();
    }

    @Test
    void rs06InscricaoQueNaoExisteTambemDa403() throws Exception {
        mockMvc.perform(post("/inscricoes/999999/cancelar").with(comoLia()).with(csrf()))
                .andExpect(status().isForbidden());
    }

    // ---------- RF13: minhas inscrições ----------

    @Test
    void listaSoAsInscricoesDoUsuarioLogado() throws Exception {
        Atividade oficina = criarAtividade(evento, "Oficina da Lia", AMANHA.plusHours(3), 10);
        inscrever(lia, oficina);
        inscrever(rui, palestra);

        mockMvc.perform(get("/inscricoes").with(comoLia()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Oficina da Lia")))
                .andExpect(content().string(not(containsString("Palestra de abertura"))))
                .andExpect(content().string(containsString("Aguardando")))
                .andExpect(content().string(containsString("Cancelar")));
    }

    @Test
    void eventoEncerradoMostraPresencaECertificadoSoParaQuemEsteve() throws Exception {
        Atividade oficina = criarAtividade(evento, "Oficina N5", AMANHA.plusHours(3), 10);
        inscrever(lia, palestra).setPresente(true);
        inscrever(lia, oficina);
        evento.setStatus(StatusEvento.ENCERRADO);

        String pagina = mockMvc.perform(get("/inscricoes").with(comoLia()))
                .andExpect(content().string(containsString(">Sim<")))
                .andExpect(content().string(containsString(">Não<")))
                .andReturn().getResponse().getContentAsString();

        // Um link só: na linha da palestra (presente), não na da oficina (ausente).
        assertThat(pagina.split("/certificados/" + evento.getId(), -1)).hasSize(2);
    }

    @Test
    void atividadeQueTerminaEmOutroDiaMostraADataDoFim() throws Exception {
        Atividade imersao = criarAtividade(evento, "Imersão N5", AMANHA, AMANHA.plusDays(1));
        String fim = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").format(AMANHA.plusDays(1));
        inscrever(lia, imersao);

        mockMvc.perform(get("/eventos/{id}", evento.getId()).with(comoLia()))
                .andExpect(content().string(containsString(fim)));
        mockMvc.perform(get("/inscricoes").with(comoLia()))
                .andExpect(content().string(containsString(fim)));
    }

    @Test
    void semInscricoesMostraConviteParaVerEventos() throws Exception {
        mockMvc.perform(get("/inscricoes").with(comoLia()))
                .andExpect(content().string(containsString("Você ainda não se inscreveu")));
    }

    // ---------- Apoio ----------

    private RequestPostProcessor comoLia() {
        return user(LIA).roles("PARTICIPANTE");
    }

    private Evento criarEvento(String titulo, StatusEvento status) {
        Categoria categoria = categoriaRepository.findAll().getFirst();
        Usuario organizador = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR).orElseThrow();
        Evento novo = new Evento(titulo, AMANHA.toLocalDate().minusDays(1), AMANHA.toLocalDate().plusDays(1),
                categoria, organizador);
        novo.setStatus(status);
        return eventoRepository.save(novo);
    }

    private Atividade criarAtividade(Evento dono, String titulo, LocalDateTime inicio, int vagas) {
        return criarAtividade(dono, titulo, inicio, inicio.plusHours(2), vagas);
    }

    private Atividade criarAtividade(Evento dono, String titulo, LocalDateTime inicio, LocalDateTime fim) {
        return criarAtividade(dono, titulo, inicio, fim, 10);
    }

    private Atividade criarAtividade(Evento dono, String titulo, LocalDateTime inicio, LocalDateTime fim, int vagas) {
        Atividade atividade = new Atividade(titulo, "Prof. N5", TipoAtividade.PALESTRA,
                inicio, fim, vagas, 2);
        dono.adicionarAtividade(atividade);
        return atividadeRepository.save(atividade);
    }

    private Inscricao inscrever(Usuario usuario, Atividade atividade) {
        return inscricaoRepository.save(new Inscricao(usuario, atividade));
    }
}
