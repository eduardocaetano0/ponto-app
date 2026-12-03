package br.com.ponto.servidor.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Usuários do painel do RH (nome -> senha), vindos de variáveis de ambiente em produção.
 * Ex.: PONTO_PAINEL_USUARIOS_CAROLINE=senha.
 */
@ConfigurationProperties("ponto.painel")
public record PainelProperties(Map<String, String> usuarios) {
    public PainelProperties {
        usuarios = usuarios == null ? Map.of() : Map.copyOf(usuarios);
    }
}
