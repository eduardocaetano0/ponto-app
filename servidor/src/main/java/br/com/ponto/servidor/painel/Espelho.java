package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.Ocorrencia;
import br.com.ponto.servidor.dominio.TipoMarcacao;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/** A folha (espelho de ponto) de um funcionário num mês. */
public record Espelho(Funcionario funcionario, YearMonth mes, List<Dia> dias, Duration total) {

    /**
     * Um dia da folha.
     *
     * @param batidas    as batidas que valem (ATIVAS), por tipo
     * @param historico  todas as do dia, inclusive corrigidas, para o RH ver o que mudou
     * @param previsto   horas da jornada que o dia cobra (zero sem jornada, com ocorrência, hoje ou no futuro)
     * @param atraso     atraso na entrada além da tolerância (zero se no horário)
     * @param pendencia  o que falta resolver, ou null
     */
    public record Dia(LocalDate data, Map<TipoMarcacao, Marcacao> batidas, List<Marcacao> historico,
                      Ocorrencia ocorrencia, Duration trabalhado, Duration previsto, Duration atraso, String pendencia) {

        public Marcacao batida(TipoMarcacao tipo) {
            return batidas.get(tipo);
        }

        public boolean temCorrecao() {
            return historico.stream().anyMatch(m -> m.getSituacao() != Marcacao.Situacao.ATIVA
                    || m.getOrigem() == Marcacao.Origem.AJUSTE_RH);
        }
    }

    public Duration totalAtraso() {
        return dias.stream().map(Dia::atraso).reduce(Duration.ZERO, Duration::plus);
    }

    public Duration totalPrevisto() {
        return dias.stream().map(Dia::previsto).reduce(Duration.ZERO, Duration::plus);
    }

    /** Horas trabalhadas menos as previstas: negativo = ficou devendo. */
    public Duration saldo() {
        return total.minus(totalPrevisto());
    }

    public long pendencias() {
        return dias.stream().filter(d -> d.pendencia() != null).count();
    }
}
