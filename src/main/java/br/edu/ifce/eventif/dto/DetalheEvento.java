package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Evento;

import java.util.List;

/** Página de detalhes do evento (RF10, tela 2): o evento e as atividades dele, em ordem de início. */
public record DetalheEvento(Evento evento, List<AtividadeDetalhe> atividades) {
}
