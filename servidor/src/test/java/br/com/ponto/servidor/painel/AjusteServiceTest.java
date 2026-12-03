package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
class AjusteServiceTest {

    @Autowired AjusteService ajustes;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired MarcacaoRepository marcacoes;

    @Test
    void tirarDaFolhaEVoltarFicamGravados() {
        Funcionario f = funcionarios.save(new Funcionario("7001", "Teste Ajuste", "1111"));
        LocalDateTime dia = LocalDateTime.of(2026, 11, 10, 8, 0);
        Marcacao m = ajustes.lancarBatida(f, dia, TipoMarcacao.ENTRADA, "teste", "caroline");

        ajustes.desconsiderar(m.getId(), "bateu errado", "caroline");
        assertEquals(Marcacao.Situacao.DESCONSIDERADA, marcacoes.findById(m.getId()).orElseThrow().getSituacao());

        ajustes.restaurar(m.getId(), "caroline");
        assertEquals(Marcacao.Situacao.ATIVA, marcacoes.findById(m.getId()).orElseThrow().getSituacao());
    }

    @Test
    void naoVoltaSeJaTemOutraDoMesmoTipoValendo() {
        Funcionario f = funcionarios.save(new Funcionario("7002", "Teste Conflito", "2222"));
        LocalDateTime dia = LocalDateTime.of(2026, 11, 11, 8, 0);
        Marcacao primeira = ajustes.lancarBatida(f, dia, TipoMarcacao.ENTRADA, "teste", "caroline");
        ajustes.desconsiderar(primeira.getId(), "errada", "caroline");
        ajustes.lancarBatida(f, dia.plusMinutes(5), TipoMarcacao.ENTRADA, "a certa", "caroline");

        assertThrows(IllegalArgumentException.class, () -> ajustes.restaurar(primeira.getId(), "caroline"));
    }
}
