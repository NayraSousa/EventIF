package br.edu.ifce.eventif.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
public class Perfil {

    // Nomes dos perfis. Use estas constantes em vez de repetir as strings.
    public static final String PARTICIPANTE = "ROLE_PARTICIPANTE";
    public static final String ORGANIZADOR = "ROLE_ORGANIZADOR";
    public static final String ADMIN = "ROLE_ADMIN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String nome;

    // Lado inverso do relacionamento; quem manda é Usuario.perfis.
    @ManyToMany(mappedBy = "perfis")
    private Set<Usuario> usuarios = new HashSet<>();

    protected Perfil() {
    }

    public Perfil(String nome) {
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

    public Set<Usuario> getUsuarios() {
        return usuarios;
    }

    // Dois perfis são iguais quando têm o mesmo nome (chave natural). Isso mantém o
    // Set<Perfil> de Usuario correto mesmo com objetos vindos de transações diferentes.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Perfil outro)) {
            return false;
        }
        return Objects.equals(nome, outro.nome);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(nome);
    }
}
