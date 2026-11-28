package br.edu.ifce.eventif.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * Validação própria (Bean Validation): limita o texto em BYTES no UTF-8, não em caracteres.
 *
 * Existe por causa do BCrypt, que recusa senhas com mais de 72 bytes (lança exceção, e a tela
 * mostraria erro 500). O @Size conta caracteres, e uma letra acentuada ("ç", "ã") ocupa 2 bytes:
 * uma senha de 40 caracteres acentuados passaria pelo @Size(max = 72) e quebraria no BCrypt.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TamanhoMaximoEmBytes.Validador.class)
public @interface TamanhoMaximoEmBytes {

    int value();

    String message();

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<TamanhoMaximoEmBytes, String> {

        private int maximo;

        @Override
        public void initialize(TamanhoMaximoEmBytes anotacao) {
            this.maximo = anotacao.value();
        }

        @Override
        public boolean isValid(String valor, ConstraintValidatorContext contexto) {
            // Vazio ou nulo é assunto do @NotBlank, como nas outras anotações.
            return valor == null || valor.getBytes(StandardCharsets.UTF_8).length <= maximo;
        }
    }
}
