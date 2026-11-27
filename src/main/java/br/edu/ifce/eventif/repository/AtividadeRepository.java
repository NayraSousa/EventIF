package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Atividade;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AtividadeRepository extends JpaRepository<Atividade, Long> {

    List<Atividade> findByEventoIdOrderByInicioAsc(Long eventoId);

    // N5 (RN05): SELECT ... FOR UPDATE. Trava a linha da atividade até o fim da transação da inscrição.
    // Duas pessoas disputando a última vaga entram uma de cada vez: a segunda só conta os inscritos
    // depois que a primeira terminou, e vê a vaga esgotada.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Atividade a where a.id = :id")
    Optional<Atividade> buscarComTrava(@Param("id") Long id);
}
