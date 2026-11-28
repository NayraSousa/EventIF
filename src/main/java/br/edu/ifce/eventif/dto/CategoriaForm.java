package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Categoria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Formulário de categoria (RF03, tela 10), validado com Bean Validation (RT03).
 * O máximo de 100 é o tamanho da coluna Categoria.nome; sem ele, um nome longo viraria erro 500.
 * Nome repetido é regra de negócio e fica no CategoriaService.
 */
public class CategoriaForm {

    @NotBlank(message = "Campo obrigatório.")
    @Size(max = 100, message = "O nome deve ter no máximo 100 caracteres.")
    private String nome;

    /** Preenche o formulário de edição com o nome atual. */
    public static CategoriaForm de(Categoria categoria) {
        CategoriaForm form = new CategoriaForm();
        form.nome = categoria.getNome();
        return form;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }
}
