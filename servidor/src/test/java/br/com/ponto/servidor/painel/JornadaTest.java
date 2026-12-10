package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Jornada fixa no lugar da escala: horas previstas, saldo e atraso. */
@SpringBootTest
@ActiveProfiles("test")
class JornadaTest {

    @Autowired EspelhoService espelhos;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired AjusteService ajustes;

    @Test
    void previstoSaldoEAtrasoVemDaJornada() {
        Funcionario f = new Funcionario("9101", "Jornada", "5555");
        f.setInicio(LocalDate.of(2026, 11, 1));
        f.setJornada(LocalTime.of(8, 30), LocalTime.of(15, 0), 30); // 6h por dia
        funcionarios.save(f);
        // dia 2: chegou 08:55 (25 min de atraso) e trabalhou 6h; dia 3: folga lançada pelo RH
        ajustes.lancarBatida(f, LocalDate.of(2026, 11, 2).atTime(8, 55), TipoMarcacao.ENTRADA, "teste", "rh");
        ajustes.lancarBatida(f, LocalDate.of(2026, 11, 2).atTime(15, 25), TipoMarcacao.SAIDA, "teste", "rh");
        ajustes.lancarOcorrencia(f, LocalDate.of(2026, 11, 3), TipoOcorrencia.FOLGA, null, "rh");

        // "hoje" é dia 5: cobra os dias 1, 2 e 4 (o 3 é folga; o 5 ainda está em andamento)
        var e = espelhos.montar(f, YearMonth.of(2026, 11), LocalDate.of(2026, 11, 5));

        assertEquals(Duration.ofHours(18), e.totalPrevisto());
        assertEquals(Duration.ofMinutes(6 * 60 + 30), e.total());
        assertEquals(Duration.ofMinutes(-11 * 60 - 30), e.saldo());
        assertEquals(Duration.ofMinutes(25), e.totalAtraso());
        assertEquals(Duration.ZERO, e.dias().get(2).previsto(), "folga não cobra jornada");
    }

    @Test
    void semJornadaNaoTemPrevistoNemAtraso() {
        Funcionario f = new Funcionario("9102", "Sem jornada", "6666");
        f.setInicio(LocalDate.of(2026, 11, 1));
        funcionarios.save(f);
        ajustes.lancarBatida(f, LocalDate.of(2026, 11, 2).atTime(11, 0), TipoMarcacao.ENTRADA, "teste", "rh");

        var e = espelhos.montar(f, YearMonth.of(2026, 11), LocalDate.of(2026, 11, 5));

        assertEquals(Duration.ZERO, e.totalPrevisto());
        assertEquals(Duration.ZERO, e.totalAtraso());
    }

    @Test
    void jornadaInvalidaNaoEntra() {
        Funcionario f = new Funcionario("9103", "Validação", "7777");
        assertThrows(IllegalArgumentException.class, () -> f.setJornada(LocalTime.of(15, 0), LocalTime.of(8, 30), 30));
        assertThrows(IllegalArgumentException.class, () -> f.setJornada(LocalTime.of(8, 30), LocalTime.of(9, 0), 30));
        assertThrows(IllegalArgumentException.class, () -> f.setJornada(LocalTime.of(8, 30), null, 30));
        assertNull(f.jornadaPrevista(), "nada foi gravado");

        f.setJornada(LocalTime.of(8, 30), LocalTime.of(15, 0), null); // sem intervalo = 0 min
        assertEquals(Duration.ofMinutes(6 * 60 + 30), f.jornadaPrevista());
        f.setJornada(null, null, null);
        assertNull(f.jornadaPrevista(), "dá para tirar a jornada");
    }
}
