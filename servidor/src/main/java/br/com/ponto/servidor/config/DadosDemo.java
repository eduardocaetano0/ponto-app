package br.com.ponto.servidor.config;

import br.com.ponto.servidor.PontoServidorApplication;
import br.com.ponto.servidor.dominio.Escala;
import br.com.ponto.servidor.dominio.EscalaRepository;
import br.com.ponto.servidor.dominio.Foto;
import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.Ocorrencia;
import br.com.ponto.servidor.dominio.OcorrenciaRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import br.com.ponto.servidor.dominio.Turno;
import br.com.ponto.servidor.dominio.TurnoRepository;
import br.com.ponto.servidor.terminal.TerminalService;
import jakarta.persistence.EntityManager;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Só no perfil "demo": enche o banco vazio com funcionários e o mês passado de batidas,
 * com os casos que o RH precisa ver (falta, atestado, folga, saída esquecida, ajuste, troca).
 * Para ver: mvn spring-boot:run -Dspring-boot.run.profiles=dev,demo
 */
@Component
@Profile("demo")
@Order(2) // depois dos turnos padrão
class DadosDemo implements CommandLineRunner {

    private final FuncionarioRepository funcionarios;
    private final MarcacaoRepository marcacoes;
    private final OcorrenciaRepository ocorrencias;
    private final EntityManager em;
    private final TurnoRepository turnos;
    private final EscalaRepository escalas;
    private final Random rnd = new Random(42);
    private byte[] jpeg;

    DadosDemo(FuncionarioRepository funcionarios, MarcacaoRepository marcacoes,
              OcorrenciaRepository ocorrencias, EntityManager em, TurnoRepository turnos, EscalaRepository escalas) {
        this.funcionarios = funcionarios;
        this.marcacoes = marcacoes;
        this.ocorrencias = ocorrencias;
        this.em = em;
        this.turnos = turnos;
        this.escalas = escalas;
    }

    @Override
    @Transactional
    public void run(String... args) throws IOException {
        if (funcionarios.count() > 0) return;
        jpeg = fotoDeExemplo();

        List<Funcionario> lista = List.of(
                new Funcionario("0001", "Ana Souza", "1234"),
                new Funcionario("0002", "Bruno Lima", "2345"),
                new Funcionario("0003", "Carla Mendes", "3456"),
                new Funcionario("0004", "Diego Rocha", "4567"),
                new Funcionario("0005", "Fernanda Alves", "5678"));
        funcionarios.saveAll(lista);

        LocalDate hoje = LocalDate.now(PontoServidorApplication.FUSO);
        LocalDate inicio = hoje.minusMonths(1).withDayOfMonth(1);
        LocalDate fimDaEscala = hoje.withDayOfMonth(hoje.lengthOfMonth());
        Turno abertura = turnos.findByAtivoTrueOrderByEntradaAsc().get(0);
        List<Turno> ativos = turnos.findByAtivoTrueOrderByEntradaAsc();
        for (int i = 0; i < lista.size(); i++) {
            Funcionario f = lista.get(i);
            for (LocalDate d = inicio; !d.isAfter(fimDaEscala); d = d.plusDays(1)) {
                // folga no domingo; dias que já passaram na abertura (as batidas de exemplo são de manhã);
                // de hoje em diante cada um num turno, para a escala ficar variada
                Turno t = d.getDayOfWeek() == DayOfWeek.SUNDAY ? null
                        : d.isBefore(hoje) ? abertura : ativos.get(i % ativos.size());
                escalas.save(new Escala(f, d, t));
                if (d.isBefore(hoje)) diaDe(i, f, d);
            }
        }
    }

    private void diaDe(int i, Funcionario f, LocalDate d) {
        int dia = d.getDayOfMonth();
        if (d.getDayOfWeek() == DayOfWeek.SUNDAY) return; // folga na escala
        if (i == 1 && dia == 10) return; // faltou e ninguém lançou nada: aparece como pendência
        if (i == 2 && dia == 14) {
            ocorrencia(f, d, TipoOcorrencia.ATESTADO, "Atestado de 1 dia");
            return;
        }
        if (i == 3 && dia == 25) {
            ocorrencia(f, d, TipoOcorrencia.TROCA_DE_FOLGA, "Trocou a folga com o Bruno");
            return;
        }

        LocalDateTime entrada = d.atTime(LocalTime.of(8, 30)).plusSeconds(varia(600));
        if (i == 1 && dia % 6 == 0) entrada = entrada.plusMinutes(25); // chegou atrasado
        LocalDateTime intervalo = d.atTime(LocalTime.of(12, 0)).plusSeconds(varia(900));
        LocalDateTime retorno = intervalo.plusMinutes(30).plusSeconds(varia(180));
        LocalDateTime saida = d.atTime(LocalTime.of(15, 0)).plusSeconds(varia(600));

        batida(f, TipoMarcacao.ENTRADA, entrada);
        if (i == 4 && dia == 7) {
            // bateu errado e desfez na hora
            Marcacao errada = batida(f, TipoMarcacao.INTERVALO, intervalo.minusHours(3));
            errada.mudarSituacao(Marcacao.Situacao.DESFEITA, "funcionário", null);
        }
        batida(f, TipoMarcacao.INTERVALO, intervalo);
        batida(f, TipoMarcacao.RETORNO, retorno);
        if (i == 0 && dia == 18) return; // esqueceu a saída: pendência
        if (i == 3 && dia == 21) {
            marcacoes.save(Marcacao.ajusteRh(f, TipoMarcacao.SAIDA, saida, instante(saida).plusSeconds(86_400),
                    "Esqueceu de bater a saída, confirmado com o gerente", "caroline", null));
            return;
        }
        batida(f, TipoMarcacao.SAIDA, saida);
    }

    private Marcacao batida(Funcionario f, TipoMarcacao tipo, LocalDateTime quando) {
        Foto foto = new Foto(jpeg);
        em.persist(foto);
        return marcacoes.save(Marcacao.doTerminal(f, tipo, quando, instante(quando).plusSeconds(2),
                UUID.randomUUID().toString(), foto, TerminalService.sha256(jpeg)));
    }

    private void ocorrencia(Funcionario f, LocalDate d, TipoOcorrencia tipo, String obs) {
        ocorrencias.save(new Ocorrencia(f, d, tipo, obs, "caroline", instante(d.atTime(9, 0))));
    }

    private long varia(int segundos) {
        return rnd.nextInt(2 * segundos) - segundos;
    }

    private static Instant instante(LocalDateTime t) {
        return t.atZone(PontoServidorApplication.FUSO).toInstant();
    }

    private static byte[] fotoDeExemplo() throws IOException {
        var img = new BufferedImage(120, 160, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(new Color(0x6A2381));
        g.fillRect(0, 0, 120, 160);
        g.setColor(new Color(0xDCC8E6));
        g.fillOval(30, 30, 60, 70);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        return out.toByteArray();
    }
}
