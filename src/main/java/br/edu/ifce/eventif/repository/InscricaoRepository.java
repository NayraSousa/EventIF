package br.edu.ifce.eventif.repository;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Inscricao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InscricaoRepository extends JpaRepository<Inscricao, Long> {

    long countByAtividadeId(Long atividadeId);

    boolean existsByUsuarioIdAndAtividadeId(Long usuarioId, Long atividadeId);

    List<Inscricao> findByUsuarioEmail(String email);

    // RS06: a inscrição só é encontrada se for do usuário logado.
    Optional<Inscricao> findByIdAndUsuarioEmail(Long id, String email);

    List<Inscricao> findByAtividadeId(Long atividadeId);

    // RF14 (certificado): as atividades vêm na mesma consulta, em ordem de início.
    @EntityGraph(attributePaths = {"atividade", "usuario"})
    List<Inscricao> findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrueOrderByAtividadeInicioAsc(Long eventoId, String email);

    // RF08 (tela 9): inscritos da atividade em ordem alfabética, com o usuário na mesma consulta (sem N+1).
    @EntityGraph(attributePaths = "usuario")
    List<Inscricao> findByAtividadeIdOrderByUsuarioNomeAscIdAsc(Long atividadeId);

    // RF13 (Minhas inscrições): atividade e evento vêm na mesma consulta, para a tabela não fazer
    // uma consulta extra por linha (N+1).
    @EntityGraph(attributePaths = {"atividade", "atividade.evento"})
    List<Inscricao> findByUsuarioEmailOrderByAtividadeInicioAscIdAsc(String email);

    // EX02: atividades em que o usuário já está inscrito e cujo horário cruza com [inicio, fim).
    // Dois horários se cruzam quando cada um começa antes de o outro terminar. Encostar não conta:
    // uma atividade que termina às 10:00 não conflita com outra que começa às 10:00.
    // Só contam eventos PUBLICADOS: um evento encerrado antes da hora não acontece mais e não ocupa a agenda.
    @Query("""
            select a from Inscricao i join i.atividade a
            where i.usuario.id = :usuarioId and a.inicio < :fim and a.fim > :inicio
              and a.evento.status = br.edu.ifce.eventif.model.StatusEvento.PUBLICADO
            order by a.inicio""")
    List<Atividade> findAtividadesEmConflito(@Param("usuarioId") Long usuarioId,
                                             @Param("inicio") LocalDateTime inicio,
                                             @Param("fim") LocalDateTime fim);

    // EX02 na página do evento: as inscrições que ainda podem conflitar com alguma coisa, ou seja,
    // de eventos PUBLICADOS e que ainda não terminaram. O histórico antigo não é carregado.
    @Query("""
            select a from Inscricao i join i.atividade a
            where i.usuario.email = :email and a.fim > :agora
              and a.evento.status = br.edu.ifce.eventif.model.StatusEvento.PUBLICADO
            order by a.inicio""")
    List<Atividade> findAtividadesQuePodemConflitar(@Param("email") String email,
                                                    @Param("agora") LocalDateTime agora);

    // RF10: em quais atividades deste evento o usuário logado já está inscrito.
    List<Inscricao> findByUsuarioEmailAndAtividadeEventoId(String email, Long eventoId);
}
