package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.TipoMarcacao;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static br.com.ponto.servidor.dominio.TipoMarcacao.ENTRADA;
import static br.com.ponto.servidor.dominio.TipoMarcacao.INTERVALO;
import static br.com.ponto.servidor.dominio.TipoMarcacao.RETORNO;
import static br.com.ponto.servidor.dominio.TipoMarcacao.SAIDA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EspelhoServiceTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 3);

    private static Map<TipoMarcacao, LocalDateTime> batidas(Object... tipoEHora) {
        Map<TipoMarcacao, LocalDateTime> m = new EnumMap<>(TipoMarcacao.class);
        for (int i = 0; i < tipoEHora.length; i += 2) {
            m.put((TipoMarcacao) tipoEHora[i], DIA.atTime(java.time.LocalTime.parse((String) tipoEHora[i + 1])));
        }
        return m;
    }

    @Test
    void diaCompletoDescontaOIntervalo() {
        var h = batidas(ENTRADA, "08:00", INTERVALO, "12:00", RETORNO, "13:00", SAIDA, "17:30");
        assertEquals(Duration.ofMinutes(8 * 60 + 30), EspelhoService.horasTrabalhadas(h));
    }

    @Test
    void semIntervaloContaEntradaASaida() {
        assertEquals(Duration.ofHours(6), EspelhoService.horasTrabalhadas(batidas(ENTRADA, "09:00", SAIDA, "15:00")));
    }

    @Test
    void parIncompletoNaoConta() {
        assertEquals(Duration.ofHours(4), EspelhoService.horasTrabalhadas(batidas(ENTRADA, "08:00", INTERVALO, "12:00", RETORNO, "13:00")));
    }

    @Test
    void pendencias() {
        assertEquals("Sem batida", EspelhoService.pendencia(DIA, HOJE, batidas(), null));
        assertEquals("Falta a saída", EspelhoService.pendencia(DIA, HOJE, batidas(ENTRADA, "08:00", INTERVALO, "12:00", RETORNO, "13:00"), null));
        assertEquals("Falta o retorno do intervalo", EspelhoService.pendencia(DIA, HOJE, batidas(ENTRADA, "08:00", INTERVALO, "12:00", SAIDA, "17:00"), null));
        assertEquals("Falta a entrada", EspelhoService.pendencia(DIA, HOJE, batidas(SAIDA, "17:00"), null));
        assertNull(EspelhoService.pendencia(DIA, HOJE, batidas(ENTRADA, "08:00", SAIDA, "17:00"), null));
        assertNull(EspelhoService.pendencia(DIA, HOJE, batidas(ENTRADA, "08:00", INTERVALO, "12:00", RETORNO, "13:00", SAIDA, "17:30"), null));
        assertNull(EspelhoService.pendencia(HOJE, HOJE, batidas(), null), "hoje ainda está em andamento");
        assertNull(EspelhoService.pendencia(HOJE.plusDays(1), HOJE, batidas(), null), "dia futuro");
    }

    @Test
    void retornoSemIntervaloViraPendencia() {
        // Sem o intervalo, a manhã não entra nas horas; o RH precisa ver para lançar a batida.
        assertEquals("Falta o intervalo", EspelhoService.pendencia(DIA, HOJE, batidas(ENTRADA, "08:00", RETORNO, "13:00", SAIDA, "17:30"), null));
    }

    @Test
    void batidasForaDeOrdemViramPendencia() {
        assertEquals("Batidas fora de ordem", EspelhoService.pendencia(DIA, HOJE,
                batidas(ENTRADA, "08:00", INTERVALO, "12:00", RETORNO, "11:00", SAIDA, "17:00"), null));
        assertEquals("Batidas fora de ordem", EspelhoService.pendencia(DIA, HOJE, batidas(ENTRADA, "17:00", SAIDA, "08:00"), null));
    }

    @Test
    void diasVisiveisComAFolhaRecolhida() {
        var nov = java.time.YearMonth.of(2026, 11);
        // mês passado: os 4 últimos dias do mês
        assertEquals(Set.of(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 30)),
                PainelController.diasVisiveis(nov, HOJE));
        // mês atual no dia 3: só os dias 1 a 3
        assertEquals(Set.of(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), HOJE),
                PainelController.diasVisiveis(java.time.YearMonth.of(2026, 12), HOJE));
        // mês futuro: os 4 primeiros
        assertEquals(4, PainelController.diasVisiveis(java.time.YearMonth.of(2027, 1), HOJE).size());
    }

    @Test
    void atrasoSoDepoisDaTolerancia() {
        var previsto = DIA.atTime(8, 30);
        var tol = Duration.ofMinutes(10);
        assertEquals(Duration.ZERO, EspelhoService.atraso(previsto, DIA.atTime(8, 40), tol), "10 min: dentro da tolerância");
        assertEquals(Duration.ofMinutes(25), EspelhoService.atraso(previsto, DIA.atTime(8, 55), tol));
        assertEquals(Duration.ZERO, EspelhoService.atraso(previsto, DIA.atTime(8, 15), tol), "chegou cedo");
        assertEquals(Duration.ZERO, EspelhoService.atraso(previsto, null, tol), "sem entrada não é atraso (é pendência)");
    }
}
