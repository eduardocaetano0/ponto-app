package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.LocalDate;

/** O que o RH lança num dia: folga (inclusive programada), falta, atestado, troca... Uma por dia. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"funcionario_id", "data"}))
public class Ocorrencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Funcionario funcionario;

    @Column(nullable = false)
    private LocalDate data;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoOcorrencia tipo;

    @Column(length = 500)
    private String observacao;

    @Column(nullable = false, length = 60)
    private String registradoPor;

    @Column(nullable = false)
    private Instant registradoEm;

    protected Ocorrencia() {
    }

    public Ocorrencia(Funcionario funcionario, LocalDate data, TipoOcorrencia tipo, String observacao,
                      String registradoPor, Instant registradoEm) {
        this.funcionario = funcionario;
        this.data = data;
        this.tipo = tipo;
        this.observacao = observacao;
        this.registradoPor = registradoPor;
        this.registradoEm = registradoEm;
    }

    public void atualizar(TipoOcorrencia tipo, String observacao, String usuario, Instant quando) {
        this.tipo = tipo;
        this.observacao = observacao;
        this.registradoPor = usuario;
        this.registradoEm = quando;
    }

    public Long getId() { return id; }
    public Funcionario getFuncionario() { return funcionario; }
    public LocalDate getData() { return data; }
    public TipoOcorrencia getTipo() { return tipo; }
    public String getObservacao() { return observacao; }
    public String getRegistradoPor() { return registradoPor; }
    public Instant getRegistradoEm() { return registradoEm; }
}
