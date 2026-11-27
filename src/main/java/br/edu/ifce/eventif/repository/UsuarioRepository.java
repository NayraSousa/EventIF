package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    // Tela 10 (usuários). O @EntityGraph traz os perfis na mesma consulta; sem ele, o EAGER de
    // Usuario.perfis faria uma consulta extra por usuário (N+1).
    @EntityGraph(attributePaths = "perfis")
    List<Usuario> findAllByOrderByNomeAscIdAsc();

    // RF04: organizador com eventos não perde o perfil (os eventos ficariam sem quem os gerencie).
    @Query("select count(e) from Evento e where e.organizador.id = :usuarioId")
    long contarEventosOrganizados(@Param("usuarioId") Long usuarioId);
}
