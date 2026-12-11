package br.com.ponto.servidor.config;

import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Perfil demo: os dados já estão gravados quando o servidor termina de subir (antes ficavam para depois). */
@SpringBootTest
@ActiveProfiles({"test", "demo"})
class DadosDemoTest {

    @Autowired FuncionarioRepository funcionarios;
    @Autowired MarcacaoRepository marcacoes;

    @Test
    void funcionariosEBatidasProntosAoSubir() {
        assertEquals(5, funcionarios.count());
        assertTrue(marcacoes.count() > 0);
    }
}
