package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
}
