package br.edu.ifce.eventif.model;

/**
 * RASCUNHO → PUBLICADO → ENCERRADO é o caminho normal (RF06). CANCELADO é a saída para um evento
 * publicado que não vai acontecer: só antes do início da primeira atividade, e sem certificado.
 * ENCERRADO e CANCELADO são finais: o evento fica congelado.
 */
public enum StatusEvento {
    RASCUNHO,
    PUBLICADO,
    ENCERRADO,
    CANCELADO
}
