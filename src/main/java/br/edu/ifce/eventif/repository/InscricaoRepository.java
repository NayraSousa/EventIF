package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Inscricao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InscricaoRepository extends JpaRepository<Inscricao, Long> {

    long countByAtividadeId(Long atividadeId);

    boolean existsByUsuarioIdAndAtividadeId(Long usuarioId, Long atividadeId);

    List<Inscricao> findByUsuarioEmail(String email);

    Optional<Inscricao> findByIdAndUsuarioEmail(Long id, String email);

    List<Inscricao> findByAtividadeId(Long atividadeId);

    List<Inscricao> findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrue(Long eventoId, String email);
}
