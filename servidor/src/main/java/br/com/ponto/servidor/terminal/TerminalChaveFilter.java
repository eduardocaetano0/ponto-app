package br.com.ponto.servidor.terminal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Só o celular da loja, que conhece a chave, fala com a API.
 * Sem chave configurada, recusa tudo (falha fechada).
 * Não é @Component de propósito: só entra na cadeia de segurança do /api.
 */
public class TerminalChaveFilter extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Terminal-Chave";

    private final byte[] chave;

    public TerminalChaveFilter(String chave) {
        this.chave = chave == null ? new byte[0] : chave.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String enviada = req.getHeader(CABECALHO);
        boolean ok = chave.length > 0 && enviada != null
                && MessageDigest.isEqual(chave, enviada.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Terminal não autorizado");
            return;
        }
        chain.doFilter(req, res);
    }
}
