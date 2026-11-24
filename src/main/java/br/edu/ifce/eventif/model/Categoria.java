package br.edu.ifce.eventif.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    // TODO (Julia, junto com a entidade Evento): o PDF exige @OneToMany com Evento.
    // Acrescentar aqui:
    //   @OneToMany(mappedBy = "categoria")
    //   private List<Evento> eventos = new ArrayList<>();
    // O lado dono é Evento.categoria (@ManyToOne). Fica de fora agora porque Evento ainda não existe.

    protected Categoria() {
    }

    public Categoria(String nome) {
        this.nome = nome;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }
}
