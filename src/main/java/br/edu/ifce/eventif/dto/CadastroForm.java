package br.edu.ifce.eventif.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Dados do formulário de cadastro (RF01), validados com Bean Validation (RT03).
 *
 * É um objeto separado da entidade Usuario de propósito: o formulário recebe a senha em texto
 * e não tem perfis nem "ativo", que são decididos pelo service.
 *
 * Os tamanhos máximos batem com as colunas de Usuario. O limite de 72 BYTES na senha vem do BCrypt,
 * que não aceita senhas maiores (sem ele, uma senha enorme viraria erro 500); ver TamanhoMaximoEmBytes.
 */
public class CadastroForm {

    @NotBlank(message = "Campo obrigatório.")
    @Size(max = 100, message = "O nome deve ter no máximo 100 caracteres.")
    private String nome;

    @NotBlank(message = "Campo obrigatório.")
    @Email(message = "E-mail inválido.")
    @Size(max = 150, message = "O e-mail deve ter no máximo 150 caracteres.")
    private String email;

    // O mínimo de 6 é um @Pattern, e não @Size(min = 6), porque o @Size também reclamaria da senha
    // vazia, e o campo mostraria duas mensagens. A regex aceita vazio ou só espaços (o @NotBlank já
    // cuida desse caso) e exige pelo menos 6 caracteres no resto.
    @NotBlank(message = "Campo obrigatório.")
    @Pattern(regexp = "\\s*|.{6,}", flags = Pattern.Flag.DOTALL,
            message = "A senha deve ter pelo menos 6 caracteres.")
    @TamanhoMaximoEmBytes(value = 72,
            message = "A senha deve ter no máximo 72 caracteres (letras com acento contam como 2).")
    private String senha;

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }
}
