package br.edu.ifce.eventif.dto;

import java.time.LocalDateTime;

/**
 * Uma linha de "Minhas inscrições" (RF13, tela 4). A presença e os botões já vêm decididos pelo
 * InscricaoService, para a regra não ficar espalhada no template.
 */
public record MinhaInscricao(
        Long id,
        Long eventoId,
        String evento,
        boolean eventoPublicado,
        String atividade,
        LocalDateTime inicio,
        LocalDateTime fim,
        Presenca presenca,
        boolean podeCancelar,
        boolean temCertificado) {

    /**
     * Inscricao.presente é um boolean, então "Aguardando" e "Não" são os dois casos de presente = false:
     * enquanto o evento não foi encerrado, o organizador ainda pode marcar a presença (Aguardando);
     * depois de encerrado, falso quer dizer que a pessoa faltou (Não). Evento cancelado não aconteceu,
     * então não tem presença (Evento cancelado).
     */
    public enum Presenca {
        SIM("Sim"),
        NAO("Não"),
        AGUARDANDO("Aguardando"),
        EVENTO_CANCELADO("Evento cancelado");

        private final String descricao;

        Presenca(String descricao) {
            this.descricao = descricao;
        }

        public String getDescricao() {
            return descricao;
        }
    }
}
