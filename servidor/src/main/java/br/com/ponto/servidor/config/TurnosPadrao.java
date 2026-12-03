package br.com.ponto.servidor.config;

import br.com.ponto.servidor.dominio.Turno;
import br.com.ponto.servidor.dominio.TurnoRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.List;

/** Banco sem turnos: cria os da escala atual da loja (dez/2026). Depois o RH edita pelo painel. */
@Component
@Order(1)
class TurnosPadrao implements CommandLineRunner {

    private final TurnoRepository turnos;

    TurnosPadrao(TurnoRepository turnos) {
        this.turnos = turnos;
    }

    @Override
    public void run(String... args) {
        if (turnos.count() > 0) return;
        turnos.saveAll(List.of(
                new Turno("Abertura", LocalTime.of(8, 30), LocalTime.of(15, 0), 30),
                new Turno("Manhã", LocalTime.of(10, 0), LocalTime.of(16, 30), 30),
                new Turno("Intermediário", LocalTime.of(13, 0), LocalTime.of(19, 30), 30),
                new Turno("Noite", LocalTime.of(15, 0), LocalTime.of(21, 30), 30),
                new Turno("Fechamento", LocalTime.of(16, 0), LocalTime.of(22, 30), 30)));
    }
}
