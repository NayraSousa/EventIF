package br.edu.ifce.eventif.config;

import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * RT04 (parte de Nayra) e RS07 (usuário ADMIN criado na subida da aplicação).
 *
 * Roda uma vez a cada subida, depois que o contexto do Spring está pronto (CommandLineRunner).
 * É idempotente: só cria o que ainda não existe, então reiniciar a aplicação não duplica nada.
 *
 * @Order(1): roda antes do SeedEventos da Julia (@Order(2)), que precisa do organizador e das
 * categorias criados aqui.
 *
 * As senhas abaixo são só de teste e estão documentadas no README (seção 2.3 do DIVISAO.md).
 */
@Component
@Order(1)
public class SeedUsuarios implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedUsuarios.class);

    public static final String EMAIL_ADMIN = "admin@eventif.com";
    public static final String EMAIL_ORGANIZADOR = "organizador@eventif.com";
    public static final String EMAIL_PARTICIPANTE = "participante@eventif.com";

    public static final String CATEGORIA_SEMANA = "Semana de Curso";
    public static final String CATEGORIA_CONGRESSO = "Congresso";

    private final PerfilRepository perfilRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final PasswordEncoder passwordEncoder;

    public SeedUsuarios(PerfilRepository perfilRepository,
                        UsuarioRepository usuarioRepository,
                        CategoriaRepository categoriaRepository,
                        PasswordEncoder passwordEncoder) {
        this.perfilRepository = perfilRepository;
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Perfil participante = garantirPerfil(Perfil.PARTICIPANTE);
        Perfil organizador = garantirPerfil(Perfil.ORGANIZADOR);
        Perfil admin = garantirPerfil(Perfil.ADMIN);

        // Um único perfil por usuário (decisão da seção 2.3 do DIVISAO.md).
        garantirUsuario("Administrador", EMAIL_ADMIN, "admin123", admin);
        garantirUsuario("Organizador de Teste", EMAIL_ORGANIZADOR, "org123", organizador);
        garantirUsuario("Participante de Teste", EMAIL_PARTICIPANTE, "part123", participante);

        // Categorias só entram com a tabela vazia: se o admin renomear ou apagar uma,
        // a próxima subida não recria nem duplica.
        if (categoriaRepository.count() == 0) {
            categoriaRepository.save(new Categoria(CATEGORIA_SEMANA));
            categoriaRepository.save(new Categoria(CATEGORIA_CONGRESSO));
            log.info("Seed: categorias '{}' e '{}' criadas", CATEGORIA_SEMANA, CATEGORIA_CONGRESSO);
        }
    }

    private Perfil garantirPerfil(String nome) {
        return perfilRepository.findByNome(nome).orElseGet(() -> {
            log.info("Seed: perfil {} criado", nome);
            return perfilRepository.save(new Perfil(nome));
        });
    }

    private void garantirUsuario(String nome, String email, String senha, Perfil perfil) {
        if (usuarioRepository.existsByEmail(email)) {
            return;
        }
        // A senha vai para o banco já como hash BCrypt (RS03), nunca em texto.
        Usuario usuario = new Usuario(nome, email, passwordEncoder.encode(senha));
        usuario.getPerfis().add(perfil);
        usuarioRepository.save(usuario);
        log.info("Seed: usuário {} criado com o perfil {}", email, perfil.getNome());
    }
}
