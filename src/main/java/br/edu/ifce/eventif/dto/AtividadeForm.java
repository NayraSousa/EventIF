package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.TipoAtividade;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Dados do formulário de atividade (RF07, tela 8), validados com Bean Validation (RT03).
 *
 * Separado da entidade Atividade de propósito: o formulário não tem evento. O evento vem da URL
 * e passa pelo RS05 no service, então um "eventoId" forjado no POST é ignorado.
 *
 * Os tamanhos máximos batem com as colunas de Atividade (sem eles, um texto longo viraria erro 500).
 * As regras de datas (RN02) e de vagas x inscritos ficam no AtividadeService, não aqui.
 */
public class AtividadeForm {

    // Formato que o <input type="datetime-local"> envia e espera receber.
    private static final String DATA_HORA = "yyyy-MM-dd'T'HH:mm";

    @NotBlank(message = "Campo obrigatório.")
    @Size(max = 150, message = "O título deve ter no máximo 150 caracteres.")
    private String titulo;

    @Size(max = 2000, message = "A descrição deve ter no máximo 2000 caracteres.")
    private String descricao;

    @NotBlank(message = "Campo obrigatório.")
    @Size(max = 100, message = "O ministrante deve ter no máximo 100 caracteres.")
    private String ministrante;

    @NotNull(message = "Campo obrigatório.")
    private TipoAtividade tipo;

    @NotNull(message = "Campo obrigatório.")
    @DateTimeFormat(pattern = DATA_HORA)
    private LocalDateTime inicio;

    @NotNull(message = "Campo obrigatório.")
    @DateTimeFormat(pattern = DATA_HORA)
    private LocalDateTime fim;

    @NotNull(message = "Campo obrigatório.")
    @Positive(message = "Deve ser maior que zero.")
    @Max(value = 10_000, message = "Deve ser no máximo 10000.")
    private Integer vagas;

    @NotNull(message = "Campo obrigatório.")
    @Positive(message = "Deve ser maior que zero.")
    @Max(value = 1_000, message = "Deve ser no máximo 1000.")
    private Integer cargaHoraria;

    /** Preenche o formulário de edição com os dados atuais da atividade. */
    public static AtividadeForm de(Atividade atividade) {
        AtividadeForm form = new AtividadeForm();
        form.titulo = atividade.getTitulo();
        form.descricao = atividade.getDescricao();
        form.ministrante = atividade.getMinistrante();
        form.tipo = atividade.getTipo();
        form.inicio = atividade.getInicio();
        form.fim = atividade.getFim();
        form.vagas = atividade.getVagas();
        form.cargaHoraria = atividade.getCargaHoraria();
        return form;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getMinistrante() {
        return ministrante;
    }

    public void setMinistrante(String ministrante) {
        this.ministrante = ministrante;
    }

    public TipoAtividade getTipo() {
        return tipo;
    }

    public void setTipo(TipoAtividade tipo) {
        this.tipo = tipo;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }

    public void setInicio(LocalDateTime inicio) {
        this.inicio = inicio;
    }

    public LocalDateTime getFim() {
        return fim;
    }

    public void setFim(LocalDateTime fim) {
        this.fim = fim;
    }

    public Integer getVagas() {
        return vagas;
    }

    public void setVagas(Integer vagas) {
        this.vagas = vagas;
    }

    public Integer getCargaHoraria() {
        return cargaHoraria;
    }

    public void setCargaHoraria(Integer cargaHoraria) {
        this.cargaHoraria = cargaHoraria;
    }
}
