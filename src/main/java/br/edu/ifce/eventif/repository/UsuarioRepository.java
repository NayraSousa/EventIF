package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    // EX02: SELECT ... FOR UPDATE na linha do usuário durante a inscrição. A trava da atividade (RN05)
    // não basta aqui: duas abas inscrevendo a mesma pessoa em duas atividades diferentes travariam
    // linhas diferentes, e as duas passariam pela checagem de conflito. Com esta trava, as inscrições
    // de uma mesma pessoa acontecem uma de cada vez.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.email = :email")
    Optional<Usuario> buscarComTrava(@Param("email") String email);

    // Tela 10 (usuários). O @EntityGraph traz os perfis na mesma consulta; sem ele, o EAGER de
    // Usuario.perfis faria uma consulta extra por usuário (N+1).
    @EntityGraph(attributePaths = "perfis")
    List<Usuario> findAllByOrderByNomeAscIdAsc();

    // RF04: organizador com eventos não perde o perfil (os eventos ficariam sem quem os gerencie).
    @Query("select count(e) from Evento e where e.organizador.id = :usuarioId")
    long contarEventosOrganizados(@Param("usuarioId") Long usuarioId);

    // RF04: participante com inscrições não vira organizador (perderia o acesso a elas e aos certificados).
    @Query("select count(i) from Inscricao i where i.usuario.id = :usuarioId")
    long contarInscricoes(@Param("usuarioId") Long usuarioId);
}
