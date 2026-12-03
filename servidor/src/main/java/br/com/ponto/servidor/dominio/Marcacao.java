package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Uma batida de ponto. Nada é apagado: correções mudam a situação e,
 * quando o RH ajusta, uma nova marcação aponta para a que ela substitui.
 */
@Entity
public class Marcacao {

    public enum Origem { TERMINAL, AJUSTE_RH }

    public enum Situacao {
        /** Vale para a folha. */
        ATIVA,
        /** O próprio funcionário desfez logo depois de marcar. */
        DESFEITA,
        /** O RH lançou outra no lugar. */
        SUBSTITUIDA,
        /** O RH tirou da folha, com justificativa. */
        DESCONSIDERADA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Funcionario funcionario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMarcacao tipo;

    /** Hora oficial da batida: a hora em que a foto foi tirada no terminal (ou a lançada pelo RH). */
    @Column(nullable = false)
    private LocalDateTime dataHora;

    /** Quando o servidor recebeu. Se for muito diferente de dataHora, a batida veio da fila offline. */
    @Column(nullable = false)
    private Instant recebidoEm;

    /** Id gerado no celular: o mesmo envio repetido (fila offline) não vira duas batidas. */
    @Column(unique = true, length = 64)
    private String idLocal;

    @OneToOne(fetch = FetchType.LAZY)
    private Foto foto;

    /** SHA-256 da foto, em hexadecimal: prova de que a imagem não foi trocada depois. */
    @Column(length = 64)
    private String fotoSha256;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Origem origem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Situacao situacao = Situacao.ATIVA;

    /** Cada mudança soma seu motivo aqui (cabem umas 4 de 500 letras). */
    @Column(length = 2000)
    private String justificativa;

    /** Usuário do painel que fez o ajuste, ou "funcionário" quando desfeita no terminal. */
    @Column(length = 60)
    private String alteradoPor;

    /** Marcação que esta substitui (ajuste do RH). */
    private Long substituiId;

    protected Marcacao() {
    }

    public static Marcacao doTerminal(Funcionario f, TipoMarcacao tipo, LocalDateTime dataHora,
                                      Instant recebidoEm, String idLocal, Foto foto, String fotoSha256) {
        Marcacao m = new Marcacao();
        m.funcionario = f;
        m.tipo = tipo;
        m.dataHora = dataHora;
        m.recebidoEm = recebidoEm;
        m.idLocal = idLocal;
        m.foto = foto;
        m.fotoSha256 = fotoSha256;
        m.origem = Origem.TERMINAL;
        return m;
    }

    public static Marcacao ajusteRh(Funcionario f, TipoMarcacao tipo, LocalDateTime dataHora, Instant recebidoEm,
                                    String justificativa, String usuario, Long substituiId) {
        Marcacao m = new Marcacao();
        m.funcionario = f;
        m.tipo = tipo;
        m.dataHora = dataHora;
        m.recebidoEm = recebidoEm;
        m.origem = Origem.AJUSTE_RH;
        m.justificativa = justificativa;
        m.alteradoPor = usuario;
        m.substituiId = substituiId;
        return m;
    }

    public void mudarSituacao(Situacao nova, String usuario, String justificativa) {
        this.situacao = nova;
        this.alteradoPor = usuario;
        if (justificativa != null) {
            // Soma ao motivo anterior em vez de trocar: o histórico precisa mostrar por que a batida foi lançada.
            String junto = this.justificativa == null ? justificativa : this.justificativa + " | " + justificativa;
            this.justificativa = junto.length() > 2000 ? junto.substring(0, 2000) : junto;
        }
    }

    public Long getId() { return id; }
    public Funcionario getFuncionario() { return funcionario; }
    public TipoMarcacao getTipo() { return tipo; }
    public LocalDateTime getDataHora() { return dataHora; }
    public Instant getRecebidoEm() { return recebidoEm; }
    public String getIdLocal() { return idLocal; }
    public Foto getFoto() { return foto; }
    public String getFotoSha256() { return fotoSha256; }
    public Origem getOrigem() { return origem; }
    public Situacao getSituacao() { return situacao; }
    public String getJustificativa() { return justificativa; }
    public String getAlteradoPor() { return alteradoPor; }
    public Long getSubstituiId() { return substituiId; }
    /** A imagem ainda existe (depois do prazo de retenção só fica o hash). */
    public boolean temFoto() { return foto != null; }
}
