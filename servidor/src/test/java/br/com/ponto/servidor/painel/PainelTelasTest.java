package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.Escala;
import br.com.ponto.servidor.dominio.EscalaRepository;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import br.com.ponto.servidor.dominio.Turno;
import br.com.ponto.servidor.dominio.TurnoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

import static org.hamcrest.Matchers.containsString;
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
    @Autowired TurnoRepository turnos;
    @Autowired EscalaRepository escalas;

    @Test
    void telasAbremComDados() throws Exception {
        Funcionario f = funcionarios.save(new Funcionario("8001", "Teste Telas", "3333"));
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
                .andExpect(content().string(containsString("Voltar para a folha")));
        mvc.perform(get("/painel/planilha").param("mes", mes.toString())).andExpect(status().isOk());
        mvc.perform(get("/painel/escala").param("mes", mes.toString()).param("q", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Como na planilha")))
                .andExpect(content().string(containsString("08:30 às 15:00")));
        mvc.perform(get("/painel/escala/planilha").param("mes", mes.toString()).param("q", "0")).andExpect(status().isOk());
    }

    @Test
    void turnoDesativadoContinuaSelecionadoNaGrade() throws Exception {
        Funcionario f = funcionarios.save(new Funcionario("8002", "Teste Escala", "4444"));
        Turno velho = turnos.save(new Turno("Turno Velho", LocalTime.of(7, 0), LocalTime.of(12, 0), 30));
        escalas.save(new Escala(f, LocalDate.of(2026, 11, 5), velho));
        velho.setAtivo(false);
        turnos.save(velho);

        // Sem a opção marcada, o navegador mandaria "—" ao salvar e o dia seria apagado.
        mvc.perform(get("/painel/escala").param("mes", "2026-11").param("q", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("title=\"Turno Velho 07:00 às 12:00\" selected=\"selected\"")));
    }
}
