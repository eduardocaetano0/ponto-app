package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Escala;
import br.com.ponto.servidor.dominio.EscalaRepository;
import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Turno;
import br.com.ponto.servidor.dominio.TurnoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Monta e salva a escala: quem trabalha em qual turno (ou folga) em cada dia. */
@Service
public class EscalaService {

    /** Valor do campo da grade que significa folga; vazio = dia sem escala. */
    public static final String FOLGA = "F";

    private final EscalaRepository escalas;
    private final FuncionarioRepository funcionarios;
    private final TurnoRepository turnos;

    public EscalaService(EscalaRepository escalas, FuncionarioRepository funcionarios, TurnoRepository turnos) {
        this.escalas = escalas;
        this.funcionarios = funcionarios;
        this.turnos = turnos;
    }

    /** Mês inteiro (quinzena 0) ou 1ª (1 a 15) / 2ª (16 ao fim) quinzena. */
    public record Periodo(YearMonth mes, int quinzena) {
        public LocalDate inicio() { return quinzena == 2 ? mes.atDay(16) : mes.atDay(1); }
        public LocalDate fim() { return quinzena == 1 ? mes.atDay(15) : mes.atEndOfMonth(); }
        public List<LocalDate> dias() { return inicio().datesUntil(fim().plusDays(1)).toList(); }
    }

    /** Uma célula da grade de montar: nome do campo do formulário e o valor salvo. */
    public record Celula(LocalDate data, String campo, String valor) {
    }

    public record LinhaFuncionario(Funcionario funcionario, List<Celula> celulas) {
    }

    /** Uma linha da visão "como na planilha": um turno (ou a folga) e os nomes em cada dia. */
    public record LinhaTurno(Turno turno, Map<LocalDate, List<String>> nomes) {
        public boolean folga() { return turno == null; }
    }

    @Transactional(readOnly = true)
    public List<LinhaFuncionario> grade(Periodo p) {
        Map<String, Escala> salvas = escalas.findByDataBetween(p.inicio(), p.fim()).stream()
                .collect(Collectors.toMap(e -> chave(e.getFuncionario(), e.getData()), Function.identity()));
        List<LinhaFuncionario> linhas = new ArrayList<>();
        for (Funcionario f : funcionarios.findByAtivoTrueOrderByNomeAsc()) {
            List<Celula> celulas = p.dias().stream().map(d -> {
                Escala e = salvas.get(chave(f, d));
                String valor = e == null ? "" : e.isFolga() ? FOLGA : String.valueOf(e.getTurno().getId());
                return new Celula(d, "c_" + chave(f, d), valor);
            }).toList();
            linhas.add(new LinhaFuncionario(f, celulas));
        }
        return linhas;
    }

    @Transactional(readOnly = true)
    public List<LinhaTurno> visaoPorTurno(Periodo p) {
        List<Escala> doPeriodo = escalas.findByDataBetween(p.inicio(), p.fim());
        Map<Long, LinhaTurno> porTurno = new LinkedHashMap<>();
        for (Turno t : turnos.findByAtivoTrueOrderByEntradaAsc()) {
            porTurno.put(t.getId(), new LinhaTurno(t, vazio(p)));
        }
        LinhaTurno folga = new LinhaTurno(null, vazio(p));
        for (Escala e : doPeriodo) {
            LinhaTurno linha = e.isFolga() ? folga
                    : porTurno.computeIfAbsent(e.getTurno().getId(), id -> new LinhaTurno(e.getTurno(), vazio(p)));
            linha.nomes().get(e.getData()).add(e.getFuncionario().getNome());
        }
        List<LinhaTurno> resultado = new ArrayList<>(porTurno.values());
        resultado.add(folga);
        return resultado;
    }

    /** Salva a grade enviada pelo formulário: campo "c_{funcionario}_{data}" = id do turno, "F" (folga) ou vazio. */
    @Transactional
    public void salvar(Periodo p, Map<String, String> campos) {
        Map<Long, Turno> turnosPorId = turnos.findAll().stream().collect(Collectors.toMap(Turno::getId, Function.identity()));
        for (Funcionario f : funcionarios.findByAtivoTrueOrderByNomeAsc()) {
            for (LocalDate d : p.dias()) {
                String valor = campos.get("c_" + chave(f, d));
                if (valor == null) continue;
                var existente = escalas.findByFuncionarioAndData(f, d);
                if (valor.isBlank()) {
                    existente.ifPresent(escalas::delete);
                    continue;
                }
                Turno turno = null;
                if (!FOLGA.equals(valor)) {
                    turno = turnosPorId.get(parseId(valor));
                    if (turno == null) throw new IllegalArgumentException("Turno inválido na escala");
                }
                if (existente.isPresent()) existente.get().setTurno(turno);
                else escalas.save(new Escala(f, d, turno));
            }
        }
    }

    private static Map<LocalDate, List<String>> vazio(Periodo p) {
        Map<LocalDate, List<String>> m = new LinkedHashMap<>();
        p.dias().forEach(d -> m.put(d, new ArrayList<>()));
        return m;
    }

    private static String chave(Funcionario f, LocalDate d) {
        return f.getId() + "_" + d;
    }

    private static long parseId(String v) {
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Turno inválido na escala");
        }
    }
}
