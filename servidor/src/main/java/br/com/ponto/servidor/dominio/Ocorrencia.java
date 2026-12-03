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

import br.com.ponto.servidor.PontoServidorApplication;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * O que o RH lança num dia: folga (inclusive programada), falta, atestado, troca... Uma por dia.
 * Nada é apagado: trocar ou remover deixa o que era antes no histórico.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"funcionario_id", "data"}))
public class Ocorrencia {

    private static final DateTimeFormatter QUANDO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(PontoServidorApplication.FUSO);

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

    /** Cada troca ou remoção soma aqui o que era antes, com quem mudou e quando. */
    @Column(length = 2000)
    private String historico;

    /** Removida pelo RH: não vale na folha, mas continua guardada. */
    @Column(length = 60)
    private String removidaPor;

    private Instant removidaEm;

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

    /** Troca o que vale no dia (ou lança de novo num dia removido), guardando o anterior no histórico. */
    public void atualizar(TipoOcorrencia tipo, String observacao, String usuario, Instant quando) {
        if (!isRemovida() && (tipo != this.tipo || !Objects.equals(observacao, this.observacao))) {
            anotar("Trocada por " + usuario + " em " + QUANDO.format(quando) + " (era " + descricao() + ")");
        }
        this.tipo = tipo;
        this.observacao = observacao;
        this.registradoPor = usuario;
        this.registradoEm = quando;
        this.removidaPor = null;
        this.removidaEm = null;
    }

    public void remover(String usuario, Instant quando) {
        anotar("Removida por " + usuario + " em " + QUANDO.format(quando) + " (era " + descricao() + ")");
        this.removidaPor = usuario;
        this.removidaEm = quando;
    }

    private String descricao() {
        return tipo.getRotulo() + (observacao == null ? "" : " - " + observacao)
                + ", lançada por " + registradoPor + " em " + QUANDO.format(registradoEm);
    }

    private void anotar(String texto) {
        String junto = historico == null ? texto : historico + " | " + texto;
        // Se passar do tamanho da coluna, perde o mais antigo, nunca o mais novo.
        this.historico = junto.length() > 2000 ? junto.substring(junto.length() - 2000) : junto;
    }

    public Long getId() { return id; }
    public Funcionario getFuncionario() { return funcionario; }
    public LocalDate getData() { return data; }
    public TipoOcorrencia getTipo() { return tipo; }
    public String getObservacao() { return observacao; }
    public String getRegistradoPor() { return registradoPor; }
    public Instant getRegistradoEm() { return registradoEm; }
    public String getHistorico() { return historico; }
    public String getRemovidaPor() { return removidaPor; }
    public Instant getRemovidaEm() { return removidaEm; }
    public boolean isRemovida() { return removidaEm != null; }
}
