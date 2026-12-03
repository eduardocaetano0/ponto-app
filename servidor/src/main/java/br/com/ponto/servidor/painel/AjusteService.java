package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.Ocorrencia;
import br.com.ponto.servidor.dominio.OcorrenciaRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** O que o RH muda na folha. Sempre com justificativa e nome de quem mudou; nada é apagado. */
@Service
public class AjusteService {

    private final MarcacaoRepository marcacoes;
    private final OcorrenciaRepository ocorrencias;
    private final Clock relogio;

    public AjusteService(MarcacaoRepository marcacoes, OcorrenciaRepository ocorrencias, Clock relogio) {
        this.marcacoes = marcacoes;
        this.ocorrencias = ocorrencias;
        this.relogio = relogio;
    }

    /** Lança (ou corrige) uma batida. Se já havia uma desse tipo no dia, ela fica como SUBSTITUIDA. */
    @Transactional
    public Marcacao lancarBatida(Funcionario f, LocalDateTime dataHora, TipoMarcacao tipo,
                                 String justificativa, String usuario) {
        exigir(justificativa);
        LocalDate dia = dataHora.toLocalDate();
        Long substitui = null;
        for (Marcacao m : marcacoes.findByFuncionarioAndSituacaoAndDataHoraBetweenOrderByDataHoraAsc(
                f, Marcacao.Situacao.ATIVA, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay().minusNanos(1))) {
            if (m.getTipo() == tipo) {
                m.mudarSituacao(Marcacao.Situacao.SUBSTITUIDA, usuario, null);
                substitui = m.getId();
            }
        }
        return marcacoes.save(Marcacao.ajusteRh(f, tipo, dataHora, relogio.instant(), justificativa.trim(), usuario, substitui));
    }

    /** Tira uma batida da folha (ex.: bateu "Intervalo" no lugar de "Entrada"). */
    @Transactional
    public void desconsiderar(Marcacao m, String justificativa, String usuario) {
        exigir(justificativa);
        if (m.getSituacao() != Marcacao.Situacao.ATIVA) {
            throw new IllegalArgumentException("Essa batida já não vale na folha");
        }
        m.mudarSituacao(Marcacao.Situacao.DESCONSIDERADA, usuario, justificativa.trim());
    }

    /** Lança o motivo do dia: folga (também programada para o futuro), falta, atestado... */
    @Transactional
    public Ocorrencia lancarOcorrencia(Funcionario f, LocalDate dia, TipoOcorrencia tipo, String observacao, String usuario) {
        String obs = observacao == null || observacao.isBlank() ? null : observacao.trim();
        var existente = ocorrencias.findByFuncionarioAndData(f, dia);
        if (existente.isPresent()) {
            existente.get().atualizar(tipo, obs, usuario, relogio.instant());
            return existente.get();
        }
        return ocorrencias.save(new Ocorrencia(f, dia, tipo, obs, usuario, relogio.instant()));
    }

    @Transactional
    public void removerOcorrencia(Ocorrencia oc) {
        ocorrencias.delete(oc);
    }

    private static void exigir(String justificativa) {
        if (justificativa == null || justificativa.isBlank()) {
            throw new IllegalArgumentException("Escreva a justificativa do ajuste");
        }
    }
}
