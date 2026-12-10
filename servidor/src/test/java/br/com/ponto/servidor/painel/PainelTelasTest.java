package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Abre as telas do painel com dados: pega erro de template antes de ir para o ar. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "caroline")
class PainelTelasTest {

    @Autowired MockMvc mvc;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired AjusteService ajustes;

    @Test
    void telasAbremComDados() throws Exception {
        Funcionario novo = new Funcionario("8001", "Teste Telas", "3333");
        novo.setJornada(LocalTime.of(8, 30), LocalTime.of(15, 0), 30);
        Funcionario f = funcionarios.save(novo);
        YearMonth mes = YearMonth.of(2026, 11);
        var m = ajustes.lancarBatida(f, mes.atDay(3).atTime(8, 0), TipoMarcacao.ENTRADA, "teste", "caroline");
        ajustes.lancarBatida(f, mes.atDay(3).atTime(17, 0), TipoMarcacao.SAIDA, "teste", "caroline");
        ajustes.desconsiderar(m.getId(), "teste", "caroline");
        ajustes.lancarOcorrencia(f, LocalDate.of(2026, 11, 4), TipoOcorrencia.ATESTADO, "1 dia", "caroline");

        mvc.perform(get("/painel").param("mes", mes.toString()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Teste Telas")));
        mvc.perform(get("/painel/funcionarios/" + f.getId() + "/folha").param("mes", mes.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Folha do mês")))
                .andExpect(content().string(containsString("Voltar para a folha")))
                .andExpect(content().string(containsString("jornada 08:30 às 15:00 (0:30)")))
                .andExpect(content().string(containsString("Saldo")));
        mvc.perform(get("/painel/planilha").param("mes", mes.toString())).andExpect(status().isOk());
    }

    @Test
    void exportaSoOsFuncionariosMarcados() throws Exception {
        Funcionario a = funcionarios.save(new Funcionario("8011", "Marcado", "1111"));
        funcionarios.save(new Funcionario("8012", "Nao Marcado", "2222"));

        mvc.perform(get("/painel").param("mes", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"ids\" value=\"" + a.getId() + "\"")))
                .andExpect(content().string(containsString("Selecionar todos")));

        byte[] so = mvc.perform(get("/painel/planilha").param("mes", "2026-11").param("ids", a.getId().toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(so))) {
            assertEquals(2, wb.getNumberOfSheets(), "resumo + a aba do marcado");
            assertEquals("8011 - Marcado", wb.getSheetName(1));
        }

        byte[] todos = mvc.perform(get("/painel/planilha").param("mes", "2026-11"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(todos))) {
            assertTrue(wb.getNumberOfSheets() >= 3, "sem marcar ninguém vão todos os ativos");
        }
    }

    @Test
    void relatoriosInconsistenciasEEspelhoParaImprimir() throws Exception {
        Funcionario novo = new Funcionario("8021", "Relatorio Marcado", "4444");
        novo.setJornada(LocalTime.of(8, 30), LocalTime.of(15, 0), 30);
        Funcionario a = funcionarios.save(novo);
        funcionarios.save(new Funcionario("8022", "Relatorio Fora", "5555"));
        // Entrou 25 min atrasado e não bateu o resto: pendência e atraso no mesmo dia.
        ajustes.lancarBatida(a, LocalDate.of(2026, 11, 4).atTime(8, 55), TipoMarcacao.ENTRADA, "teste", "caroline");

        mvc.perform(get("/painel/relatorios").param("mes", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Relatório de inconsistências de ponto")))
                .andExpect(content().string(containsString("Espelho de ponto em massa")))
                .andExpect(content().string(containsString("Espelho de ponto em Excel")))
                .andExpect(content().string(containsString("pendência(s) no mês")));

        mvc.perform(get("/painel/relatorios/inconsistencias").param("mes", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Falta a saída")))
                .andExpect(content().string(containsString("Atraso de 0:25")));

        mvc.perform(get("/painel/relatorios/espelho").param("mes", "2026-11").param("ids", a.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Relatorio Marcado")))
                .andExpect(content().string(not(containsString("Relatorio Fora"))))
                .andExpect(content().string(containsString("08:55*")))
                .andExpect(content().string(containsString("Assinatura do colaborador")));

        // ⚠ ao lado do nome no painel e na folha
        mvc.perform(get("/painel").param("mes", "2026-11"))
                .andExpect(content().string(containsString("pendência(s) no mês")));
        mvc.perform(get("/painel/funcionarios/{id}/folha", a.getId()).param("mes", "2026-11"))
                .andExpect(content().string(containsString("pendência(s) no mês")))
                // linha do tempo: o dia mostra a batida, o atraso, o Anular e o "+ Adicionar evento" já com a data
                .andExpect(content().string(containsString("class=\"evento-hora\">08:55:00")))
                .andExpect(content().string(containsString("Atraso 0:25")))
                .andExpect(content().string(containsString("Anular")))
                .andExpect(content().string(containsString("Marcação manual")))
                .andExpect(content().string(containsString("name=\"data\" value=\"2026-11-04\"")));
    }
}
