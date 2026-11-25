package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    // @EntityGraph traz a categoria na mesma consulta: a home mostra o nome dela em cada card
    // e, sem isso, seria uma consulta extra por evento (N+1).
    @EntityGraph(attributePaths = "categoria")
    Page<Evento> findByStatus(StatusEvento status, Pageable pageable);

    @EntityGraph(attributePaths = "categoria")
    Page<Evento> findByStatusAndCategoriaId(StatusEvento status, Long categoriaId, Pageable pageable);

    // Lista "Meus eventos" (J3). O Sort define a ordem da tabela; a categoria vem junto pelo mesmo motivo acima.
    @EntityGraph(attributePaths = "categoria")
    List<Evento> findByOrganizadorEmail(String email, Sort sort);
}
