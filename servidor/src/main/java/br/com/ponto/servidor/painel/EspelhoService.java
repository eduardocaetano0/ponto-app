package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Escala;
import br.com.ponto.servidor.dominio.EscalaRepository;
import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.Ocorrencia;
import br.com.ponto.servidor.dominio.OcorrenciaRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Monta a folha do mês: batidas, horas, ocorrências e pendências. */
@Service
public class EspelhoService {

    private final MarcacaoRepository marcacoes;
    private final OcorrenciaRepository ocorrencias;
    private final FuncionarioRepository funcionarios;
    private final EscalaRepository escalas;
    private final Duration tolerancia;

    public EspelhoService(MarcacaoRepository marcacoes, OcorrenciaRepository ocorrencias,
                          FuncionarioRepository funcionarios, EscalaRepository escalas,
                          @Value("${ponto.tolerancia-atraso-minutos:10}") int toleranciaMinutos) {
        this.marcacoes = marcacoes;
        this.ocorrencias = ocorrencias;
        this.funcionarios = funcionarios;
        this.escalas = escalas;
        this.tolerancia = Duration.ofMinutes(toleranciaMinutos);
    }

    @Transactional(readOnly = true)
    public Espelho montar(Funcionario f, YearMonth mes, LocalDate hoje) {
        LocalDate inicio = mes.atDay(1);
        LocalDate fim = mes.atEndOfMonth();
        Map<LocalDate, List<Marcacao>> porDia = marcacoes
                .findByFuncionarioAndDataHoraBetweenOrderByDataHoraAsc(f, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay().minusNanos(1))
                .stream().collect(Collectors.groupingBy(m -> m.getDataHora().toLocalDate()));
        Map<LocalDate, Ocorrencia> ocorrenciaPorDia = ocorrencias
                .findByFuncionarioAndDataBetweenOrderByDataAsc(f, inicio, fim)
                .stream().filter(o -> !o.isRemovida())
                .collect(Collectors.toMap(Ocorrencia::getData, Function.identity()));
        Map<LocalDate, Escala> escalaPorDia = escalas.findByFuncionarioAndDataBetween(f, inicio, fim)
                .stream().collect(Collectors.toMap(Escala::getData, Function.identity()));
        // Desligado: só cobra batida até o último dia em que bateu.
        LocalDate ultimoDia = porDia.keySet().stream().max(LocalDate::compareTo).orElse(null);

        List<Espelho.Dia> dias = new ArrayList<>();
        Duration total = Duration.ZERO;
        for (LocalDate d = inicio; !d.isAfter(fim); d = d.plusDays(1)) {
            List<Marcacao> historico = porDia.getOrDefault(d, List.of());
            Map<TipoMarcacao, Marcacao> ativas = new EnumMap<>(TipoMarcacao.class);
            historico.stream().filter(m -> m.getSituacao() == Marcacao.Situacao.ATIVA)
                    .forEach(m -> ativas.put(m.getTipo(), m));
            Map<TipoMarcacao, LocalDateTime> horas = new EnumMap<>(TipoMarcacao.class);
            ativas.forEach((t, m) -> horas.put(t, m.getDataHora()));

            Duration trabalhado = horasTrabalhadas(horas);
            Ocorrencia oc = ocorrenciaPorDia.get(d);
            Escala esc = escalaPorDia.get(d);
            boolean naoCobra = (f.getInicio() != null && d.isBefore(f.getInicio())) || (esc != null && esc.isFolga())
                    || (!f.isAtivo() && (ultimoDia == null || d.isAfter(ultimoDia)));
            String pend = naoCobra ? null : pendencia(d, hoje, horas, oc);
            Duration atraso = esc == null || esc.isFolga() ? Duration.ZERO
                    : atraso(d.atTime(esc.getTurno().getEntrada()), horas.get(TipoMarcacao.ENTRADA), tolerancia);
            dias.add(new Espelho.Dia(d, ativas, historico, oc, esc, trabalhado, atraso, pend));
            total = total.plus(trabalhado);
        }
        return new Espelho(f, mes, dias, total);
    }

    /** Folha dos ativos e de quem foi desligado mas tem batida ou ocorrência no mês (para pendências e planilha). */
    @Transactional(readOnly = true)
    public List<Espelho> montarTodos(YearMonth mes, LocalDate hoje) {
        return funcionarios.findAllByOrderByNomeAsc().stream().map(f -> montar(f, mes, hoje))
                .filter(e -> e.funcionario().isAtivo()
                        || e.dias().stream().anyMatch(d -> !d.historico().isEmpty() || d.ocorrencia() != null))
                .toList();
    }

    /** Entrada→Intervalo + Retorno→Saída; sem intervalo, Entrada→Saída. Pares incompletos não contam. */
    static Duration horasTrabalhadas(Map<TipoMarcacao, LocalDateTime> h) {
        var entrada = h.get(TipoMarcacao.ENTRADA);
        var intervalo = h.get(TipoMarcacao.INTERVALO);
        var retorno = h.get(TipoMarcacao.RETORNO);
        var saida = h.get(TipoMarcacao.SAIDA);
        if (entrada != null && saida != null && intervalo == null && retorno == null) {
            return positivo(Duration.between(entrada, saida));
        }
        Duration d = Duration.ZERO;
        if (entrada != null && intervalo != null) d = d.plus(positivo(Duration.between(entrada, intervalo)));
        if (retorno != null && saida != null) d = d.plus(positivo(Duration.between(retorno, saida)));
        return d;
    }

    /** Atraso da entrada em relação ao turno; dentro da tolerância (ou sem entrada) é zero. */
    static Duration atraso(LocalDateTime previsto, LocalDateTime batida, Duration tolerancia) {
        if (batida == null) return Duration.ZERO;
        Duration d = Duration.between(previsto, batida);
        return d.compareTo(tolerancia) > 0 ? d : Duration.ZERO;
    }

    private static Duration positivo(Duration d) {
        return d.isNegative() ? Duration.ZERO : d;
    }

    /**
     * O que o RH precisa resolver nesse dia. Dias futuros e o dia de hoje (ainda em andamento)
     * não têm pendência. Dia com ocorrência lançada (folga, falta, atestado...) está resolvido.
     * {@code horas} precisa ser um EnumMap: a ordem dos tipos é a ordem esperada das batidas.
     */
    static String pendencia(LocalDate dia, LocalDate hoje, Map<TipoMarcacao, LocalDateTime> horas, Ocorrencia oc) {
        if (!dia.isBefore(hoje) || oc != null) return null;
        var tipos = horas.keySet();
        if (tipos.isEmpty()) return "Sem batida";
        if (!tipos.contains(TipoMarcacao.ENTRADA)) return "Falta a entrada";
        // Retorno sem intervalo: o par da manhã fica incompleto e as horas dela não contam.
        if (tipos.contains(TipoMarcacao.RETORNO) && !tipos.contains(TipoMarcacao.INTERVALO)) return "Falta o intervalo";
        if (tipos.contains(TipoMarcacao.INTERVALO) && !tipos.contains(TipoMarcacao.RETORNO)) return "Falta o retorno do intervalo";
        if (!tipos.contains(TipoMarcacao.SAIDA)) return "Falta a saída";
        LocalDateTime anterior = null;
        for (LocalDateTime h : horas.values()) {
            // Par invertido conta zero hora: precisa aparecer para o RH.
            if (anterior != null && h.isBefore(anterior)) return "Batidas fora de ordem";
            anterior = h;
        }
        return null;
    }
}
