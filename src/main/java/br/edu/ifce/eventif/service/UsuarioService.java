package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Perfil;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.PerfilRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UsuarioService {

    public static final String MSG_EMAIL_DUPLICADO = "Já existe uma conta com este e-mail.";
    static final String MSG_PERFIL_ADMIN = "O perfil de um administrador não pode ser alterado.";
    static final String MSG_JA_ORGANIZADOR = "Este usuário já é organizador.";
    static final String MSG_NAO_ORGANIZADOR = "Este usuário não é organizador.";
    static final String MSG_ORGANIZADOR_COM_EVENTOS =
            "Não é possível retirar o perfil de um organizador que possui eventos.";
    static final String MSG_PARTICIPANTE_COM_INSCRICOES =
            "Não é possível tornar organizador um participante que tem inscrições: ele perderia o acesso "
                    + "a elas e aos certificados.";

    private final UsuarioRepository usuarioRepository;
    private final PerfilRepository perfilRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PerfilRepository perfilRepository,
                          PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.perfilRepository = perfilRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * RF01: cadastro público. Toda conta nova nasce ativa e com ROLE_PARTICIPANTE.
     * RN01: o email é único; repetido lança BusinessException.
     */
    @Transactional
    public Usuario cadastrar(String nome, String email, String senha) {
        String emailNormalizado = normalizarEmail(email);

        // RN01, caso comum: o email já existe.
        if (usuarioRepository.existsByEmail(emailNormalizado)) {
            throw new BusinessException(MSG_EMAIL_DUPLICADO);
        }

        // O perfil é criado pelo SeedUsuarios na subida da aplicação.
        Perfil participante = perfilRepository.findByNome(Perfil.PARTICIPANTE)
                .orElseThrow(() -> new IllegalStateException("Perfil " + Perfil.PARTICIPANTE + " não existe"));

        // RS03: a senha vai para o banco como hash BCrypt.
        Usuario usuario = new Usuario(nome.trim(), emailNormalizado, passwordEncoder.encode(senha));
        usuario.getPerfis().add(participante);

        try {
            // saveAndFlush manda o INSERT agora, para a restrição unique do banco falhar aqui dentro.
            return usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // RN01, caso raro: duas pessoas cadastraram o mesmo email ao mesmo tempo e as duas
            // passaram pelo existsByEmail. O banco barra a segunda, e ela vê a mesma mensagem.
            throw new BusinessException(MSG_EMAIL_DUPLICADO);
        }
    }

    /**
     * RN01 na tela de cadastro: o email já pertence a uma conta? O controller usa isto para mostrar
     * o erro junto com os outros campos. O cadastrar confere de novo, porque é ele que garante a regra.
     */
    @Transactional(readOnly = true)
    public boolean emailEmUso(String email) {
        return usuarioRepository.existsByEmail(normalizarEmail(email));
    }

    // ---------- Administração de usuários (RF04, tela 10) ----------

    /** Todos os usuários em ordem alfabética, com os perfis já carregados. */
    @Transactional(readOnly = true)
    public List<Usuario> listarTodos() {
        return usuarioRepository.findAllByOrderByNomeAscIdAsc();
    }

    /**
     * RF04: conceder ORGANIZADOR substitui PARTICIPANTE (decisão da seção 2.3: um perfil por usuário).
     * O perfil de ADMIN não muda.
     *
     * Quem já tem inscrições não é promovido: /inscricoes e /certificados são só de PARTICIPANTE,
     * então a pessoa perderia o acesso a elas, não conseguiria mais cancelar, e as inscrições
     * continuariam ocupando vagas.
     */
    @Transactional
    public Usuario concederOrganizador(Long usuarioId) {
        Usuario usuario = buscarParaAlterarPerfil(usuarioId);
        if (temPerfil(usuario, Perfil.ORGANIZADOR)) {
            throw new BusinessException(MSG_JA_ORGANIZADOR);
        }
        // Mesma trava do InscricaoService.inscrever: uma inscrição em andamento termina antes de a
        // contagem ser feita, ou espera a promoção terminar (e aí é recusada, porque o perfil mudou).
        usuarioRepository.buscarComTrava(usuario.getEmail());
        if (usuarioRepository.contarInscricoes(usuarioId) > 0) {
            throw new BusinessException(MSG_PARTICIPANTE_COM_INSCRICOES);
        }
        trocarPerfil(usuario, Perfil.ORGANIZADOR);
        return usuario;
    }

    /**
     * RF04: retirar ORGANIZADOR devolve PARTICIPANTE. Organizador que tem eventos não perde o
     * perfil: os eventos dele ficariam sem ninguém para encerrar, e os certificados (RN07) nunca sairiam.
     */
    @Transactional
    public Usuario retirarOrganizador(Long usuarioId) {
        Usuario usuario = buscarParaAlterarPerfil(usuarioId);
        if (!temPerfil(usuario, Perfil.ORGANIZADOR)) {
            throw new BusinessException(MSG_NAO_ORGANIZADOR);
        }
        // Mesma trava do EventoService.criar: um evento criado neste instante entra na contagem,
        // ou espera, e aí é recusado porque o perfil já mudou.
        usuarioRepository.buscarComTrava(usuario.getEmail());
        if (usuarioRepository.contarEventosOrganizados(usuarioId) > 0) {
            throw new BusinessException(MSG_ORGANIZADOR_COM_EVENTOS);
        }
        trocarPerfil(usuario, Perfil.PARTICIPANTE);
        return usuario;
    }

    // id inexistente dá 404; ADMIN nunca tem o perfil alterado (nem por POST forjado).
    private Usuario buscarParaAlterarPerfil(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
        if (temPerfil(usuario, Perfil.ADMIN)) {
            throw new BusinessException(MSG_PERFIL_ADMIN);
        }
        return usuario;
    }

    private static boolean temPerfil(Usuario usuario, String nomePerfil) {
        return usuario.getPerfis().stream().anyMatch(p -> p.getNome().equals(nomePerfil));
    }

    // Usuario é o dono do @ManyToMany: mexer no Set dele basta para o Hibernate
    // apagar a linha antiga e inserir a nova em usuario_perfil.
    private void trocarPerfil(Usuario usuario, String nomePerfil) {
        Perfil novo = perfilRepository.findByNome(nomePerfil)
                .orElseThrow(() -> new IllegalStateException("Perfil " + nomePerfil + " não existe"));
        usuario.getPerfis().clear();
        usuario.getPerfis().add(novo);
    }

    /**
     * Decisão 3 da seção 9 do DIVISAO.md: email sem espaços e em minúsculas.
     * Usado no cadastro e no login (UsuarioDetailsService), para os dois compararem igual.
     */
    public static String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
