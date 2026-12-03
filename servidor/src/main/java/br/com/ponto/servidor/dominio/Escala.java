package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;

/** O que um funcionário faz num dia da escala: um turno, ou folga (turno vazio). */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"funcionario_id", "data"}))
public class Escala {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Funcionario funcionario;

    @Column(nullable = false)
    private LocalDate data;

    /** Vazio = folga. */
    @ManyToOne
    private Turno turno;

    protected Escala() {
    }

    public Escala(Funcionario funcionario, LocalDate data, Turno turno) {
        this.funcionario = funcionario;
        this.data = data;
        this.turno = turno;
    }

    public boolean isFolga() { return turno == null; }
    public void setTurno(Turno turno) { this.turno = turno; }

    public Long getId() { return id; }
    public Funcionario getFuncionario() { return funcionario; }
    public LocalDate getData() { return data; }
    public Turno getTurno() { return turno; }
}
