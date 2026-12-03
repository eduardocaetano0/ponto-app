package br.com.ponto.servidor.terminal;

import br.com.ponto.servidor.dominio.Foto;
import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RetencaoFotosTest {

    @Autowired RetencaoFotos retencao;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired MarcacaoRepository marcacoes;
    @Autowired EntityManager em;

    private Long batida(Funcionario f, Instant recebidoEm) {
        Foto foto = new Foto(new byte[]{(byte) 0xFF, (byte) 0xD8, 1});
        em.persist(foto);
        var m = Marcacao.doTerminal(f, TipoMarcacao.ENTRADA, LocalDateTime.now(), recebidoEm,
                UUID.randomUUID().toString(), foto, "abc123");
        return marcacoes.save(m).getId();
    }

    @Test
    void apagaSoAFotoAntigaEGuardaOHash() {
        Funcionario f = funcionarios.save(new Funcionario("7101", "Teste Retenção", "4444"));
        Long antiga = batida(f, Instant.now().minus(Duration.ofDays(400)));
        Long recente = batida(f, Instant.now().minus(Duration.ofDays(10)));

        assertTrue(retencao.apagarAntigas() >= 1);
        em.clear();

        assertTrue(marcacoes.fotoDe(antiga).isEmpty(), "foto com mais de 365 dias é apagada");
        assertEquals("abc123", marcacoes.findById(antiga).orElseThrow().getFotoSha256(), "o hash fica como prova");
        assertTrue(marcacoes.fotoDe(recente).isPresent(), "foto recente continua");
    }
}
