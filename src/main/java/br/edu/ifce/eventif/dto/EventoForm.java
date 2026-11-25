package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Evento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Dados do formulário de evento (RF05, telas 6 e 7), validados com Bean Validation (RT03).
 *
 * É separado da entidade Evento de propósito: o formulário não tem status nem organizador.
 * O status nasce RASCUNHO e só muda por publicar/encerrar (RF06); o organizador vem da sessão.
 * Assim, mesmo que alguém forje um campo "status" ou "organizador" no POST, ele é ignorado.
 *
 * Os tamanhos máximos batem com as colunas de Evento (sem eles, um texto longo viraria erro 500).
 * A regra dataFim >= dataInicio (RN02) fica no EventoService, não aqui.
 */
public class EventoForm {

    @NotBlank(message = "Campo obrigatório.")
    @Size(max = 150, message = "O título deve ter no máximo 150 caracteres.")
    private String titulo;

    @Size(max = 2000, message = "A descrição deve ter no máximo 2000 caracteres.")
    private String descricao;

    @Size(max = 150, message = "O local deve ter no máximo 150 caracteres.")
    private String local;

    // ISO (yyyy-MM-dd) é o formato que o <input type="date"> envia e espera receber.
    @NotNull(message = "Campo obrigatório.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dataInicio;

    @NotNull(message = "Campo obrigatório.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dataFim;

    @NotNull(message = "Campo obrigatório.")
    private Long categoriaId;

    /** Preenche o formulário de edição com os dados atuais do evento. */
    public static EventoForm de(Evento evento) {
        EventoForm form = new EventoForm();
        form.titulo = evento.getTitulo();
        form.descricao = evento.getDescricao();
        form.local = evento.getLocal();
        form.dataInicio = evento.getDataInicio();
        form.dataFim = evento.getDataFim();
        form.categoriaId = evento.getCategoria().getId();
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

    public String getLocal() {
        return local;
    }

    public void setLocal(String local) {
        this.local = local;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(LocalDate dataInicio) {
        this.dataInicio = dataInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public void setDataFim(LocalDate dataFim) {
        this.dataFim = dataFim;
    }

    public Long getCategoriaId() {
        return categoriaId;
    }

    public void setCategoriaId(Long categoriaId) {
        this.categoriaId = categoriaId;
    }
}
