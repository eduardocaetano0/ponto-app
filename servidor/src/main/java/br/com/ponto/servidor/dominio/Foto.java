package br.com.ponto.servidor.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Foto do rosto tirada no terminal. Fica numa tabela separada para as listas de marcações
 * não carregarem as imagens.
 * shortcut: foto guardada no próprio banco (~60 KB cada); mover para um storage de arquivos
 * quando o banco gratuito (500 MB) passar de uns 70% de uso.
 */
@Entity
public class Foto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // bytea: tipo binário do PostgreSQL (Supabase); o H2 do modo dev também aceita.
    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] dados;

    protected Foto() {
    }

    public Foto(byte[] dados) {
        this.dados = dados;
    }

    public Long getId() { return id; }
    public byte[] getDados() { return dados; }
}
