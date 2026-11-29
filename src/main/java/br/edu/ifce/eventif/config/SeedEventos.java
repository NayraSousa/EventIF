package br.edu.ifce.eventif.config;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * RT04 (parte da Julia): eventos e atividades de demonstração do organizador@eventif.com.
 *
 * - "Semana de Computação": PUBLICADO, daqui a 7 dias, com atividades abertas para inscrição.
 * - "Congresso de Tecnologia": ENCERRADO, há 20 dias, com inscrições e presença do
 *   participante@eventif.com. Assim o certificado (RF14) já pode ser demonstrado.
 *
 * As datas são relativas ao dia em que o seed roda (LocalDate.now()), nunca fixas: com data fixa,
 * o evento publicado deixaria de aceitar inscrições quando a data passasse.
 *
 * @Order(2): roda depois do SeedUsuarios (@Order(1)), que cria o organizador, o participante e as
 * categorias. É idempotente: os eventos só são criados enquanto o organizador do seed não tem nenhum
 * evento, então reiniciar a aplicação não duplica nada. A checagem não é pelo título: se o organizador
 * renomeasse um evento do seed, o reinício seguinte criaria outro igual (achado da revisão de 29/11).
 *
 * Os dados entram direto pelos repositories, sem passar pelos services: a inscrição e a presença
 * do evento encerrado não seriam possíveis pelas regras normais (RN03, RN06), e isso é de propósito.
 */
@Component
@Order(2)
public class SeedEventos implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedEventos.class);

    public static final String EVENTO_PUBLICADO = "Semana de Computação";
    public static final String EVENTO_ENCERRADO = "Congresso de Tecnologia";

    private final EventoRepository eventoRepository;
    private final InscricaoRepository inscricaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;

    public SeedEventos(EventoRepository eventoRepository,
                       InscricaoRepository inscricaoRepository,
                       UsuarioRepository usuarioRepository,
                       CategoriaRepository categoriaRepository) {
        this.eventoRepository = eventoRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Optional<Usuario> organizador = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_ORGANIZADOR);
        Optional<Usuario> participante = usuarioRepository.findByEmail(SeedUsuarios.EMAIL_PARTICIPANTE);
        List<Categoria> categorias = categoriaRepository.findAll(Sort.by("id"));
        if (organizador.isEmpty() || participante.isEmpty() || categorias.isEmpty()) {
            log.warn("Seed: eventos não criados (faltam os usuários ou as categorias do SeedUsuarios)");
            return;
        }

        if (!eventoRepository.findByOrganizadorEmail(SeedUsuarios.EMAIL_ORGANIZADOR, Sort.unsorted()).isEmpty()) {
            return;   // já rodou antes (ou o organizador já criou os próprios eventos)
        }

        LocalDate hoje = LocalDate.now();
        criarEventoPublicado(organizador.get(), categoria(categorias, SeedUsuarios.CATEGORIA_SEMANA), hoje);
        criarEventoEncerrado(organizador.get(), participante.get(),
                categoria(categorias, SeedUsuarios.CATEGORIA_CONGRESSO), hoje);
    }

    /** Daqui a 7 a 9 dias, aberto para inscrição. Sem inscrições: o participante se inscreve na demonstração. */
    private void criarEventoPublicado(Usuario organizador, Categoria categoria, LocalDate hoje) {
        LocalDate inicio = hoje.plusDays(7);
        Evento evento = novoEvento(EVENTO_PUBLICADO, inicio, inicio.plusDays(2), categoria, organizador,
                "Palestras, minicursos e oficinas sobre desenvolvimento de software, abertos a toda a comunidade.",
                "Auditório do IFCE");

        evento.adicionarAtividade(atividade("Abertura: carreira em tecnologia", "Profa. Ana Lima",
                TipoAtividade.PALESTRA, inicio, 9, 11, 100, 2));
        evento.adicionarAtividade(atividade("Introdução ao Spring Boot", "Prof. Carlos Souza",
                TipoAtividade.MINICURSO, inicio.plusDays(1), 14, 18, 30, 4));
        // Poucas vagas de propósito: dá para mostrar "Vagas esgotadas" (RN05) com duas contas.
        evento.adicionarAtividade(atividade("Git e GitHub na prática", "Profa. Beatriz Rocha",
                TipoAtividade.OFICINA, inicio.plusDays(2), 8, 12, 2, 4));

        evento.setStatus(StatusEvento.PUBLICADO);
        eventoRepository.save(evento);   // cascade salva as atividades
        log.info("Seed: evento '{}' (PUBLICADO) criado", EVENTO_PUBLICADO);
    }

    /**
     * Há 20 e 19 dias, já ENCERRADO. O participante se inscreveu nas três atividades e teve presença
     * em duas: o certificado mostra as duas e 5 horas, e "Minhas inscrições" mostra Sim, Sim e Não.
     */
    private void criarEventoEncerrado(Usuario organizador, Usuario participante, Categoria categoria, LocalDate hoje) {
        LocalDate inicio = hoje.minusDays(20);
        Evento evento = novoEvento(EVENTO_ENCERRADO, inicio, inicio.plusDays(1), categoria, organizador,
                "Congresso com palestras e oficinas práticas. Edição encerrada.",
                "Centro de Convenções");

        Atividade seguranca = atividade("Segurança em aplicações web", "Prof. Daniel Alves",
                TipoAtividade.PALESTRA, inicio, 9, 11, 80, 2);
        Atividade docker = atividade("Docker para iniciantes", "Profa. Elisa Martins",
                TipoAtividade.OFICINA, inicio, 14, 17, 25, 3);
        Atividade testes = atividade("Testes automatizados com JUnit", "Prof. Fábio Nunes",
                TipoAtividade.MINICURSO, inicio.plusDays(1), 8, 12, 25, 4);
        evento.adicionarAtividade(seguranca);
        evento.adicionarAtividade(docker);
        evento.adicionarAtividade(testes);

        evento.setStatus(StatusEvento.ENCERRADO);
        eventoRepository.save(evento);

        inscrever(participante, seguranca, true);
        inscrever(participante, docker, true);
        inscrever(participante, testes, false);   // faltou: aparece como "Não" e fica fora do certificado
        log.info("Seed: evento '{}' (ENCERRADO) criado, com presença de {}", EVENTO_ENCERRADO, participante.getEmail());
    }

    private static Evento novoEvento(String titulo, LocalDate inicio, LocalDate fim, Categoria categoria,
                                     Usuario organizador, String descricao, String local) {
        Evento evento = new Evento(titulo, inicio, fim, categoria, organizador);
        evento.setDescricao(descricao);
        evento.setLocal(local);
        return evento;
    }

    private static Atividade atividade(String titulo, String ministrante, TipoAtividade tipo, LocalDate dia,
                                       int horaInicio, int horaFim, int vagas, int cargaHoraria) {
        return new Atividade(titulo, ministrante, tipo,
                LocalDateTime.of(dia, LocalTime.of(horaInicio, 0)), LocalDateTime.of(dia, LocalTime.of(horaFim, 0)),
                vagas, cargaHoraria);
    }

    private void inscrever(Usuario participante, Atividade atividade, boolean presente) {
        Inscricao inscricao = new Inscricao(participante, atividade);
        inscricao.setPresente(presente);
        inscricaoRepository.save(inscricao);
    }

    // A categoria do SeedUsuarios pelo nome. Se o admin a renomeou ou apagou, usa a primeira que existir.
    private static Categoria categoria(List<Categoria> categorias, String nome) {
        return categorias.stream()
                .filter(c -> c.getNome().equalsIgnoreCase(nome))
                .findFirst()
                .orElse(categorias.getFirst());
    }
}
