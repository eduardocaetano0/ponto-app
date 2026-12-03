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
     * @param pendencia  o que falta resolver, ou null
     */
    public record Dia(LocalDate data, Map<TipoMarcacao, Marcacao> batidas, List<Marcacao> historico,
                      Ocorrencia ocorrencia, Duration trabalhado, String pendencia) {

        public Marcacao batida(TipoMarcacao tipo) {
            return batidas.get(tipo);
        }

        public boolean temCorrecao() {
            return historico.stream().anyMatch(m -> m.getSituacao() != Marcacao.Situacao.ATIVA
                    || m.getOrigem() == Marcacao.Origem.AJUSTE_RH);
        }
    }

    public long pendencias() {
        return dias.stream().filter(d -> d.pendencia() != null).count();
    }
}
