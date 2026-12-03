package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.LocalDate;

@Entity
public class Funcionario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String matricula;

    @Column(nullable = false, length = 120)
    private String nome;

    /** Só os 4 primeiros dígitos do CPF: é o que o terminal confere. */
    @Column(nullable = false, length = 4)
    private String cpfInicio;

    @Column(nullable = false)
    private boolean ativo = true;

    /** Primeiro dia de trabalho: antes dele a folha não cobra batida. Vazio = sem limite. */
    private LocalDate inicio;

    protected Funcionario() {
    }

    public Funcionario(String matricula, String nome, String cpfInicio) {
        this.matricula = matricula;
        this.nome = nome;
        this.cpfInicio = cpfInicio;
    }

    public Long getId() { return id; }
    public String getMatricula() { return matricula; }
    public String getNome() { return nome; }
    public String getCpfInicio() { return cpfInicio; }
    public boolean isAtivo() { return ativo; }
    public LocalDate getInicio() { return inicio; }

    public void setNome(String nome) { this.nome = nome; }
    public void setCpfInicio(String cpfInicio) { this.cpfInicio = cpfInicio; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
    public void setInicio(LocalDate inicio) { this.inicio = inicio; }
}
