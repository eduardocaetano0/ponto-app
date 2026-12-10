package br.com.ponto.servidor.terminal;

import br.com.ponto.servidor.PontoServidorApplication;
import br.com.ponto.servidor.dominio.Foto;
import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

/** Regras do que o celular da loja pode fazer. */
@Service
public class TerminalService {

    /** Funcionário só desfaz sozinho uma batida recebida há pouco; depois disso, só o RH. */
    public static final Duration JANELA_DESFAZER = Duration.ofMinutes(10);
    /** Fila offline: aceita batidas atrasadas até 7 dias (celular ficou sem internet). */
    static final Duration ATRASO_MAXIMO = Duration.ofDays(7);
    /** Relógio do celular pode estar um pouco adiantado. */
    static final Duration ADIANTAMENTO_MAXIMO = Duration.ofMinutes(5);

    private final FuncionarioRepository funcionarios;
    private final MarcacaoRepository marcacoes;
    private final EntityManager em;
    private final Clock relogio;

    public TerminalService(FuncionarioRepository funcionarios, MarcacaoRepository marcacoes,
                           EntityManager em, Clock relogio) {
        this.funcionarios = funcionarios;
        this.marcacoes = marcacoes;
        this.em = em;
        this.relogio = relogio;
    }

    /** 403 (e não 401): o 401 fica só para a chave do terminal, assim a fila offline sabe que não adianta reenviar. */
    public Funcionario identificar(String matricula, String cpfInicio) {
        return funcionarios.findByMatricula(matricula)
                .filter(Funcionario::isAtivo)
                .filter(f -> f.getCpfInicio().equals(cpfInicio))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Matrícula ou CPF não conferem"));
    }

    public List<Marcacao> ativasDoDia(Funcionario f, LocalDate dia) {
        return marcacoes.ativasDoDia(f, dia);
    }

    public LocalDate hoje() {
        return LocalDate.now(relogio.withZone(PontoServidorApplication.FUSO));
    }

    /** Devolve a marcação criada, ou a mesma de antes se o celular reenviou o mesmo idLocal. */
    @Transactional
    public Resultado registrar(String matricula, String cpfInicio, TipoMarcacao tipo,
                               LocalDateTime dataHora, String idLocal, byte[] foto) {
        // Confere matrícula e CPF antes do reenvio: o idLocal sozinho não pode devolver a batida de outra pessoa.
        Funcionario f = identificar(matricula, cpfInicio);
        var repetida = marcacoes.findByIdLocal(idLocal).filter(m -> m.getFuncionario().getId().equals(f.getId()));
        if (repetida.isPresent()) {
            return new Resultado(repetida.get(), true);
        }

        Instant agora = relogio.instant();
        LocalDateTime agoraLocal = LocalDateTime.ofInstant(agora, PontoServidorApplication.FUSO);
        if (dataHora.isAfter(agoraLocal.plus(ADIANTAMENTO_MAXIMO))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Hora da batida está no futuro");
        }
        if (dataHora.isBefore(agoraLocal.minus(ATRASO_MAXIMO))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Batida antiga demais para o terminal; fale com o RH");
        }
        boolean jaMarcada = ativasDoDia(f, dataHora.toLocalDate()).stream().anyMatch(m -> m.getTipo() == tipo);
        if (jaMarcada) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, tipo.getRotulo() + " já foi marcada nesse dia");
        }

        Foto salva = new Foto(foto);
        em.persist(salva);
        Marcacao m = Marcacao.doTerminal(f, tipo, dataHora, agora, idLocal, salva, sha256(foto));
        return new Resultado(marcacoes.save(m), false);
    }

    @Transactional
    public void desfazer(Long id, String matricula, String cpfInicio) {
        Funcionario f = identificar(matricula, cpfInicio);
        Marcacao m = marcacoes.findById(id)
                .filter(x -> x.getFuncionario().getId().equals(f.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Marcação não encontrada"));
        if (m.getSituacao() != Marcacao.Situacao.ATIVA || m.getOrigem() != Marcacao.Origem.TERMINAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Essa marcação não pode mais ser desfeita");
        }
        if (!podeDesfazer(m.getRecebidoEm(), relogio.instant())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Prazo para corrigir acabou. Fale com o RH.");
        }
        m.mudarSituacao(Marcacao.Situacao.DESFEITA, "funcionário", null);
    }

    static boolean podeDesfazer(Instant recebidoEm, Instant agora) {
        return !agora.isBefore(recebidoEm) && Duration.between(recebidoEm, agora).compareTo(JANELA_DESFAZER) <= 0;
    }

    public static String sha256(byte[] dados) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(dados));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record Resultado(Marcacao marcacao, boolean repetida) {
    }
}
