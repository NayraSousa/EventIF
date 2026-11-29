package br.edu.ifce.eventif.controller;

import br.edu.ifce.eventif.config.SeedUsuarios;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import br.edu.ifce.eventif.service.UsuarioService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da N4: RF04 (conceder e retirar ORGANIZADOR, tela 10) e as regras de perfil da seção 2.3.
 * @Transactional desfaz os dados criados ao fim de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminUsuarioTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private InscricaoRepository inscricaoRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void listaMostraUsuariosComPerfilEBotaoCerto() throws Exception {
        mockMvc.perform(get("/admin/usuarios").with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(SeedUsuarios.EMAIL_PARTICIPANTE)))
                .andExpect(content().string(containsString("Tornar organizador")))
                .andExpect(content().string(containsString("Retirar organizador")));
    }

    @Test
    void concederTrocaParticipantePorOrganizador() throws Exception {
        Usuario usuario = usuarioService.cadastrar("Gabi", "gabi.n4@teste.com", "segredo123");

        mockMvc.perform(post("/admin/usuarios/{id}/conceder-organizador", usuario.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("sucesso",
                        "Perfil de organizador concedido a Gabi. A mudança vale a partir do próximo login."));

        assertThat(perfisDe(usuario)).containsExactly(Perfil.ORGANIZADOR);
    }

    @Test
    void retirarVoltaAParticipante() throws Exception {
        Usuario usuario = usuarioService.cadastrar("Hugo", "hugo.n4@teste.com", "segredo123");
        usuarioService.concederOrganizador(usuario.getId());

        mockMvc.perform(post("/admin/usuarios/{id}/retirar-organizador", usuario.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("sucesso",
                        "Perfil de organizador retirado de Hugo. A mudança vale a partir do próximo login."));

        assertThat(perfisDe(usuario)).containsExactly(Perfil.PARTICIPANTE);
    }

    @Test
    void perfilDoAdminNaoMuda() throws Exception {
        Usuario admin = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ADMIN).orElseThrow();

        mockMvc.perform(post("/admin/usuarios/{id}/conceder-organizador", admin.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(flash().attribute("erro", "O perfil de um administrador não pode ser alterado."));
        mockMvc.perform(post("/admin/usuarios/{id}/retirar-organizador", admin.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(flash().attribute("erro", "O perfil de um administrador não pode ser alterado."));

        assertThat(perfisDe(admin)).containsExactly(Perfil.ADMIN);
    }

    @Test
    void concederDuasVezesMostraMensagem() throws Exception {
        Usuario organizador = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR).orElseThrow();

        mockMvc.perform(post("/admin/usuarios/{id}/conceder-organizador", organizador.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(flash().attribute("erro", "Este usuário já é organizador."));
    }

    @Test
    void retirarDeQuemNaoEOrganizadorMostraMensagem() throws Exception {
        Usuario participante = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_PARTICIPANTE).orElseThrow();

        mockMvc.perform(post("/admin/usuarios/{id}/retirar-organizador", participante.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(flash().attribute("erro", "Este usuário não é organizador."));

        assertThat(perfisDe(participante)).containsExactly(Perfil.PARTICIPANTE);
    }

    @Test
    void organizadorComEventosNaoPerdeOPerfil() throws Exception {
        Usuario usuario = usuarioService.cadastrar("Iara", "iara.n4@teste.com", "segredo123");
        usuarioService.concederOrganizador(usuario.getId());
        LocalDate dia = LocalDate.of(2026, 12, 10);
        Categoria categoria = categoriaRepository.save(new Categoria("Categoria N4 usuários"));
        eventoRepository.save(new Evento("Evento da Iara", dia, dia, categoria, usuario));

        mockMvc.perform(post("/admin/usuarios/{id}/retirar-organizador", usuario.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(flash().attribute("erro",
                        "Não é possível retirar o perfil de um organizador que possui eventos."));

        assertThat(perfisDe(usuario)).containsExactly(Perfil.ORGANIZADOR);
    }

    @Test
    void usuarioQueNaoExisteDa404() throws Exception {
        mockMvc.perform(post("/admin/usuarios/999999/conceder-organizador").with(comoAdmin()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void participanteNaoConsegueSePromover() throws Exception {
        Usuario participante = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_PARTICIPANTE).orElseThrow();

        mockMvc.perform(post("/admin/usuarios/{id}/conceder-organizador", participante.getId())
                        .with(user(SeedUsuarios.EMAIL_PARTICIPANTE).roles("PARTICIPANTE")).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(perfisDe(participante)).containsExactly(Perfil.PARTICIPANTE);
    }

    @Test
    void depoisDoProximoLoginONovoOrganizadorEntraNaAreaDoOrganizador() throws Exception {
        Usuario usuario = usuarioService.cadastrar("Joana", "joana.n4@teste.com", "segredo123");
        usuarioService.concederOrganizador(usuario.getId());

        mockMvc.perform(formLogin("/login").user("email", "joana.n4@teste.com").password("senha", "segredo123"))
                .andExpect(authenticated().withRoles("ORGANIZADOR"));
    }

    @Test
    void participanteComInscricoesNaoViraOrganizador() throws Exception {
        Usuario usuario = usuarioService.cadastrar("Kaio", "kaio.n4@teste.com", "segredo123");
        Atividade atividade = atividadeEmEventoPublicado();
        inscricaoRepository.save(new Inscricao(usuario, atividade));

        mockMvc.perform(post("/admin/usuarios/{id}/conceder-organizador", usuario.getId()).with(comoAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("erro", "Não é possível tornar organizador um participante que tem "
                        + "inscrições: ele perderia o acesso a elas e aos certificados."));

        assertThat(perfisDe(usuario)).containsExactly(Perfil.PARTICIPANTE);
    }

    @Test
    void promovidoComASessaoAntigaNaoConsegueSeInscrever() throws Exception {
        Usuario usuario = usuarioService.cadastrar("Lara", "lara.n4@teste.com", "segredo123");
        Atividade atividade = atividadeEmEventoPublicado();
        usuarioService.concederOrganizador(usuario.getId());

        // A sessão ainda diz PARTICIPANTE (o perfil só muda no próximo login), mas o banco já diz ORGANIZADOR.
        mockMvc.perform(post("/inscricoes").param("atividadeId", atividade.getId().toString())
                        .with(user("lara.n4@teste.com").roles("PARTICIPANTE")).with(csrf()))
                .andExpect(flash().attribute("erro",
                        "Só participantes podem se inscrever. Se o seu perfil mudou, saia e entre de novo."));

        assertThat(inscricaoRepository.countByAtividadeId(atividade.getId())).isZero();
    }

    private RequestPostProcessor comoAdmin() {
        return user(SeedUsuarios.EMAIL_ADMIN).roles("ADMIN");
    }

    private Atividade atividadeEmEventoPublicado() {
        LocalDateTime inicio = LocalDateTime.now().plusDays(5).withHour(9).withMinute(0).withSecond(0).withNano(0);
        Categoria categoria = categoriaRepository.save(new Categoria("Categoria N4 inscrições"));
        Usuario organizador = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR).orElseThrow();
        Evento evento = new Evento("Evento N4", inicio.toLocalDate(), inicio.toLocalDate(), categoria, organizador);
        Atividade atividade = new Atividade("Palestra N4", "Prof. N4", TipoAtividade.PALESTRA,
                inicio, inicio.plusHours(2), 10, 2);
        evento.adicionarAtividade(atividade);
        evento.setStatus(StatusEvento.PUBLICADO);
        eventoRepository.save(evento);   // cascade salva a atividade
        return atividade;
    }

    // flush grava as mudanças e clear esvazia o cache do Hibernate: o findById relê do banco,
    // e o teste confere o que foi gravado em usuario_perfil, não o objeto em memória.
    private List<String> perfisDe(Usuario usuario) {
        entityManager.flush();
        entityManager.clear();
        return usuarioRepository.findById(usuario.getId()).orElseThrow()
                .getPerfis().stream().map(Perfil::getNome).toList();
    }
}
