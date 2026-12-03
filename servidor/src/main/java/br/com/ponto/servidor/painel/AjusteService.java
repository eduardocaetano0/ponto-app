package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.Ocorrencia;
import br.com.ponto.servidor.dominio.OcorrenciaRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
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
    public Marcacao desconsiderar(Long marcacaoId, String justificativa, String usuario) {
        Marcacao m = carregar(marcacaoId);
        exigir(justificativa);
        if (m.getSituacao() != Marcacao.Situacao.ATIVA) {
            throw new IllegalArgumentException("Essa batida já não vale na folha");
        }
        m.mudarSituacao(Marcacao.Situacao.DESCONSIDERADA, usuario, "Tirada da folha por " + usuario + ": " + justificativa.trim());
        return m;
    }

    /** Desfaz o "tirar da folha": a batida volta a valer, se não houver outra do mesmo tipo valendo no dia. */
    @Transactional
    public Marcacao restaurar(Long marcacaoId, String usuario) {
        Marcacao m = carregar(marcacaoId);
        if (m.getSituacao() != Marcacao.Situacao.DESCONSIDERADA) {
            throw new IllegalArgumentException("Só dá para voltar uma batida que foi tirada da folha");
        }
        LocalDate dia = m.getDataHora().toLocalDate();
        boolean ocupado = marcacoes.findByFuncionarioAndSituacaoAndDataHoraBetweenOrderByDataHoraAsc(
                        m.getFuncionario(), Marcacao.Situacao.ATIVA, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay().minusNanos(1))
                .stream().anyMatch(x -> x.getTipo() == m.getTipo());
        if (ocupado) {
            throw new IllegalArgumentException("Já existe outra batida de " + m.getTipo().getRotulo()
                    + " valendo nesse dia. Tire ela da folha antes.");
        }
        m.mudarSituacao(Marcacao.Situacao.ATIVA, usuario, "Voltou para a folha por " + usuario);
        return m;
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

    /** Tira a ocorrência da folha sem apagar: fica guardado quem removeu, quando e o que era. */
    @Transactional
    public Ocorrencia removerOcorrencia(Long ocorrenciaId, String usuario) {
        Ocorrencia oc = ocorrencias.findById(ocorrenciaId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!oc.isRemovida()) {
            oc.remover(usuario, relogio.instant());
        }
        return oc;
    }

    // Carrega dentro da transação: mudar uma entidade vinda de fora não seria gravado.
    private Marcacao carregar(Long id) {
        return marcacoes.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static void exigir(String justificativa) {
        if (justificativa == null || justificativa.isBlank()) {
            throw new IllegalArgumentException("Escreva a justificativa do ajuste");
        }
    }
}
