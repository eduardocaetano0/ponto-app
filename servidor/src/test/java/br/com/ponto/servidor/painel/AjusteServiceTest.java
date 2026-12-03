package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.Ocorrencia;
import br.com.ponto.servidor.dominio.OcorrenciaRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class AjusteServiceTest {

    @Autowired AjusteService ajustes;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired MarcacaoRepository marcacoes;
    @Autowired OcorrenciaRepository ocorrencias;

    @Test
    void tirarDaFolhaEVoltarFicamGravados() {
        Funcionario f = funcionarios.save(new Funcionario("7001", "Teste Ajuste", "1111"));
        LocalDateTime dia = LocalDateTime.of(2026, 11, 10, 8, 0);
        Marcacao m = ajustes.lancarBatida(f, dia, TipoMarcacao.ENTRADA, "esqueceu, confirmado com o gerente", "caroline");

        ajustes.desconsiderar(m.getId(), "bateu errado", "luiz");
        assertEquals(Marcacao.Situacao.DESCONSIDERADA, marcacoes.findById(m.getId()).orElseThrow().getSituacao());

        ajustes.restaurar(m.getId(), "caroline");
        Marcacao depois = marcacoes.findById(m.getId()).orElseThrow();
        assertEquals(Marcacao.Situacao.ATIVA, depois.getSituacao());
        // O motivo original do lançamento não pode sumir quando a batida é tirada e volta.
        assertEquals("esqueceu, confirmado com o gerente | Tirada da folha por luiz: bateu errado"
                + " | Voltou para a folha por caroline", depois.getJustificativa());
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

    @Test
    void ocorrenciaTrocadaERemovidaFicaNoHistorico() {
        Funcionario f = funcionarios.save(new Funcionario("7003", "Teste Ocorrência", "3333"));
        LocalDate dia = LocalDate.of(2026, 11, 12);
        Ocorrencia oc = ajustes.lancarOcorrencia(f, dia, TipoOcorrencia.FOLGA, null, "caroline");
        ajustes.lancarOcorrencia(f, dia, TipoOcorrencia.FALTA, "não avisou", "luiz");
        ajustes.removerOcorrencia(oc.getId(), "caroline");

        Ocorrencia depois = ocorrencias.findById(oc.getId()).orElseThrow();
        assertTrue(depois.isRemovida());
        assertEquals("caroline", depois.getRemovidaPor());
        assertTrue(depois.getHistorico().contains("Trocada por luiz"), depois.getHistorico());
        assertTrue(depois.getHistorico().contains("era Folga, lançada por caroline"), depois.getHistorico());
        assertTrue(depois.getHistorico().contains("Removida por caroline"), depois.getHistorico());
        assertTrue(depois.getHistorico().contains("era Falta - não avisou, lançada por luiz"), depois.getHistorico());

        // Lançar de novo no mesmo dia reaproveita o registro e ele volta a valer.
        ajustes.lancarOcorrencia(f, dia, TipoOcorrencia.ATESTADO, null, "luiz");
        assertFalse(ocorrencias.findById(oc.getId()).orElseThrow().isRemovida());
    }
}
