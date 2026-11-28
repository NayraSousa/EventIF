package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.dto.CategoriaResumo;
import br.edu.ifce.eventif.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    // Nome repetido, sem diferenciar maiúsculas ("congresso" e "Congresso" são a mesma categoria).
    boolean existsByNomeIgnoreCase(String nome);

    // Na edição, a própria categoria não conta como repetida.
    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);

    // Tela 10: cada categoria com quantos eventos tem, numa consulta só (left join conta as vazias como 0).
    @Query("""
            select new br.edu.ifce.eventif.dto.CategoriaResumo(c.id, c.nome, count(e))
            from Categoria c left join c.eventos e
            group by c.id, c.nome
            order by c.nome""")
    List<CategoriaResumo> listarComTotalDeEventos();

    // Regra auxiliar: categoria com eventos não pode ser excluída.
    @Query("select count(e) from Evento e where e.categoria.id = :categoriaId")
    long contarEventos(@Param("categoriaId") Long categoriaId);
}
