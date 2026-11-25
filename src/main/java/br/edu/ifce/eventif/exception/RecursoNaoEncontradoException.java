package br.edu.ifce.eventif.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * O registro pedido na URL não existe (ex.: /organizador/eventos/999/editar).
 *
 * @ResponseStatus faz o Spring responder 404, e a página templates/error/404.html é exibida.
 * Não é preciso capturar no controller.
 *
 * Diferente de AccessDeniedException (403): aquela é para "existe, mas não é seu" (RS05, RS06).
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
