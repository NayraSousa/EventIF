package br.edu.ifce.eventif.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dados do certificado (RF14, tela 5), montados pelo CertificadoService. O template só lê.
 *
 * Só entram as atividades em que o participante teve presença; totalHoras é a soma da carga horária delas.
 */
public record Certificado(
        String participante,
        String evento,
        String local,
        LocalDate dataInicio,
        LocalDate dataFim,
        String organizador,
        List<Item> atividades,
        int totalHoras,
        LocalDate emitidoEm) {

    /** Uma atividade com presença. */
    public record Item(String titulo, String tipo, String ministrante, LocalDateTime inicio, int cargaHoraria) {
    }
}
