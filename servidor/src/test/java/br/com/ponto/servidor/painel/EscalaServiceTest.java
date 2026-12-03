package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TurnoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class EscalaServiceTest {

    @Autowired EscalaService escala;
    @Autowired EspelhoService espelhos;
    @Autowired AjusteService ajustes;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired TurnoRepository turnos;

    @Test
    void folgaNaEscalaNaoEPendenciaEAtrasoContaDoTurno() {
        Funcionario f = funcionarios.save(new Funcionario("9101", "Teste Escala", "5555"));
        var abertura = turnos.findByAtivoTrueOrderByEntradaAsc().get(0); // 08:30 às 15:00 (turnos padrão)
        var nov = new EscalaService.Periodo(YearMonth.of(2026, 11), 1);
        LocalDate folga = LocalDate.of(2026, 11, 3);
        LocalDate trabalho = LocalDate.of(2026, 11, 4);
        escala.salvar(nov, Map.of(
                "c_" + f.getId() + "_" + folga, EscalaService.FOLGA,
                "c_" + f.getId() + "_" + trabalho, String.valueOf(abertura.getId())));
        ajustes.lancarBatida(f, trabalho.atTime(8, 55), TipoMarcacao.ENTRADA, "teste", "caroline");

        var e = espelhos.montar(f, YearMonth.of(2026, 11), LocalDate.of(2026, 12, 3));
        var diaFolga = e.dias().get(2);
        var diaTrabalho = e.dias().get(3);

        assertTrue(diaFolga.escala().isFolga());
        assertNull(diaFolga.pendencia(), "folga na escala não cobra batida");
        assertEquals(Duration.ofMinutes(25), diaTrabalho.atraso(), "entrou 08:55 no turno das 08:30");

        // a visão "como na planilha" mostra o nome no turno e na folga
        var visao = escala.visaoPorTurno(nov);
        assertTrue(visao.get(0).nomes().get(trabalho).contains("Teste Escala"));
        assertTrue(visao.get(visao.size() - 1).nomes().get(folga).contains("Teste Escala"));
    }
}
