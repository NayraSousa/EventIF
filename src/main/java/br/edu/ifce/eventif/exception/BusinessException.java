package br.edu.ifce.eventif.exception;

/**
 * Violação de regra de negócio (RN01 a RN07 e regras auxiliares).
 *
 * O service lança esta exceção com a mensagem que o usuário deve ver. O controller captura e
 * redireciona com flash: redirectAttributes.addFlashAttribute("erro", e.getMessage()).
 *
 * Não use para acesso negado: nesse caso lance AccessDeniedException (resulta em 403).
 * Mensagens e casos de cada regra: seção 9 do DIVISAO.md.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String mensagem) {
        super(mensagem);
    }
}
