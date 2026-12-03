package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Um horário de trabalho da escala, ex.: 08:30 às 15:00 com 30 min de intervalo. */
@Entity
public class Turno {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String nome;

    @Column(nullable = false)
    private LocalTime entrada;

    @Column(nullable = false)
    private LocalTime saida;

    @Column(nullable = false)
    private int intervaloMinutos;

    @Column(nullable = false)
    private boolean ativo = true;

    protected Turno() {
    }

    public Turno(String nome, LocalTime entrada, LocalTime saida, int intervaloMinutos) {
        this.nome = nome;
        this.entrada = entrada;
        this.saida = saida;
        this.intervaloMinutos = intervaloMinutos;
    }

    /** "08:30 às 15:00" */
    public String getHorario() {
        return entrada.format(HH_MM) + " às " + saida.format(HH_MM);
    }

    /** Horas de trabalho previstas (sem o intervalo). */
    public Duration getPrevisto() {
        return Duration.between(entrada, saida).minusMinutes(intervaloMinutos);
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public LocalTime getEntrada() { return entrada; }
    public LocalTime getSaida() { return saida; }
    public int getIntervaloMinutos() { return intervaloMinutos; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
}
