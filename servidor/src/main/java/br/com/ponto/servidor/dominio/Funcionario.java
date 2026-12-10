package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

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

    /** Jornada fixa (ex.: 08:30 às 15:00 com 30 min de intervalo). Vazia = sem horas previstas nem atraso. */
    private LocalTime jornadaEntrada;
    private LocalTime jornadaSaida;
    private Integer jornadaIntervaloMinutos;

    protected Funcionario() {
    }

    public Funcionario(String matricula, String nome, String cpfInicio) {
        this.matricula = matricula;
        this.nome = nome;
        this.cpfInicio = cpfInicio;
    }

    /**
     * Define a jornada: as três partes juntas, ou nenhuma (tudo null) para tirar.
     * A saída vem depois da entrada e o intervalo é menor que o tempo entre elas.
     */
    public void setJornada(LocalTime entrada, LocalTime saida, Integer intervaloMinutos) {
        boolean nenhuma = entrada == null && saida == null && intervaloMinutos == null;
        if (!nenhuma) {
            if (entrada == null || saida == null) throw new IllegalArgumentException("Jornada: informe a entrada e a saída");
            if (!saida.isAfter(entrada)) throw new IllegalArgumentException("Jornada: a saída precisa ser depois da entrada");
            int intervalo = intervaloMinutos == null ? 0 : intervaloMinutos;
            if (intervalo < 0 || intervalo >= Duration.between(entrada, saida).toMinutes()) {
                throw new IllegalArgumentException("Jornada: o intervalo precisa ser menor que o horário de trabalho");
            }
            intervaloMinutos = intervalo;
        }
        this.jornadaEntrada = entrada;
        this.jornadaSaida = saida;
        this.jornadaIntervaloMinutos = intervaloMinutos;
    }

    /** Horas previstas num dia de trabalho, ou null se não há jornada. */
    public Duration jornadaPrevista() {
        if (jornadaEntrada == null) return null;
        return Duration.between(jornadaEntrada, jornadaSaida).minusMinutes(jornadaIntervaloMinutos);
    }

    /** "08:30 às 15:00 (0:30)", como no relatório da Apponte; vazio se não há jornada. */
    public String getJornadaTexto() {
        if (jornadaEntrada == null) return "";
        return "%s às %s (%d:%02d)".formatted(jornadaEntrada, jornadaSaida,
                jornadaIntervaloMinutos / 60, jornadaIntervaloMinutos % 60);
    }

    public Long getId() { return id; }
    public String getMatricula() { return matricula; }
    public String getNome() { return nome; }
    public String getCpfInicio() { return cpfInicio; }
    public boolean isAtivo() { return ativo; }
    public LocalDate getInicio() { return inicio; }
    public LocalTime getJornadaEntrada() { return jornadaEntrada; }
    public LocalTime getJornadaSaida() { return jornadaSaida; }
    public Integer getJornadaIntervaloMinutos() { return jornadaIntervaloMinutos; }

    public void setNome(String nome) { this.nome = nome; }
    public void setCpfInicio(String cpfInicio) { this.cpfInicio = cpfInicio; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
    public void setInicio(LocalDate inicio) { this.inicio = inicio; }
}
