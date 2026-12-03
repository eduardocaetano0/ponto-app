package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class InicioFuncionarioTest {

    @Autowired EspelhoService espelhos;
    @Autowired FuncionarioRepository funcionarios;

    @Test
    void naoCobraDiasAntesDeComecar() {
        Funcionario f = new Funcionario("9001", "Novato", "4444");
        f.setInicio(LocalDate.of(2026, 11, 15));
        funcionarios.save(f);

        var espelho = espelhos.montar(f, YearMonth.of(2026, 11), LocalDate.of(2026, 12, 3));

        // só de 15 a 30/11 (16 dias sem batida); de 1 a 14 não é pendência
        assertEquals(16, espelho.pendencias());
    }
}
