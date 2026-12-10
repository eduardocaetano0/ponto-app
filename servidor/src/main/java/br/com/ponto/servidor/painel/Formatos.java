package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.PontoServidorApplication;
import br.com.ponto.servidor.dominio.Marcacao;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** Formatos usados no painel ({@code ${@fmt...}}) e na planilha. */
@Component("fmt")
public class Formatos {

    static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    public String horas(Duration d) {
        if (d == null || d.isZero()) return "";
        return "%d:%02d".formatted(d.toHours(), d.toMinutesPart());
    }

    /** Saldo com sinal, como no relatório da Apponte: "+0:11" ou "-141:21". */
    public String saldo(Duration d) {
        if (d == null || d.isZero()) return "0:00";
        return (d.isNegative() ? "-" : "+") + horas(d.abs());
    }

    public String hora(LocalDateTime t) {
        return t == null ? "" : t.format(HORA);
    }

    public String data(LocalDate d) {
        return d == null ? "" : d.format(DATA);
    }

    public String dataHora(LocalDateTime t) {
        return t == null ? "" : t.format(DATA_HORA);
    }

    public String recebido(Instant i) {
        return i == null ? "" : LocalDateTime.ofInstant(i, PontoServidorApplication.FUSO).format(DATA_HORA);
    }

    public String diaSemana(LocalDate d) {
        return d.getDayOfWeek().getDisplayName(TextStyle.SHORT, PT_BR);
    }

    public boolean fimDeSemana(LocalDate d) {
        return d.getDayOfWeek().getValue() >= 6;
    }

    public String situacao(Marcacao m) {
        return switch (m.getSituacao()) {
            case ATIVA -> m.getOrigem() == Marcacao.Origem.AJUSTE_RH ? "Vale (lançada pelo RH)" : "Vale";
            case DESFEITA -> "Desfeita pelo funcionário";
            case SUBSTITUIDA -> "Substituída por ajuste do RH";
            case DESCONSIDERADA -> "Tirada da folha";
        };
    }
}
