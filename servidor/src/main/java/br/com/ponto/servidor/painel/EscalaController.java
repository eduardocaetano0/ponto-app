package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.PontoServidorApplication;
import br.com.ponto.servidor.dominio.Turno;
import br.com.ponto.servidor.dominio.TurnoRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** Tela da escala: montar quem trabalha em cada turno e cadastrar os turnos. */
@Controller
public class EscalaController {

    private final EscalaService escala;
    private final TurnoRepository turnos;
    private final PlanilhaService planilha;
    private final Clock relogio;

    public EscalaController(EscalaService escala, TurnoRepository turnos, PlanilhaService planilha, Clock relogio) {
        this.escala = escala;
        this.turnos = turnos;
        this.planilha = planilha;
        this.relogio = relogio;
    }

    @GetMapping("/painel/escala")
    String ver(@RequestParam(required = false) String mes, @RequestParam(required = false) Integer q, Model model) {
        var p = periodo(mes, q);
        model.addAttribute("mes", p.mes());
        model.addAttribute("quinzena", p.quinzena());
        model.addAttribute("dias", p.dias());
        model.addAttribute("grade", escala.grade(p));
        model.addAttribute("visao", escala.visaoPorTurno(p));
        model.addAttribute("turnosAtivos", turnos.findByAtivoTrueOrderByEntradaAsc());
        model.addAttribute("turnos", turnos.findAllByOrderByAtivoDescEntradaAsc());
        return "escala";
    }

    @GetMapping("/painel/escala/planilha")
    ResponseEntity<byte[]> baixar(@RequestParam(required = false) String mes, @RequestParam(required = false) Integer q) {
        var p = periodo(mes, q);
        byte[] xlsx = planilha.gerarEscala(p, escala.visaoPorTurno(p));
        String nome = "escala-%s-%s.xlsx".formatted(p.mes(), p.quinzena() == 0 ? "mes" : p.quinzena() + "a-quinzena");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nome).build().toString())
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }

    @PostMapping("/painel/escala")
    String salvar(@RequestParam String mes, @RequestParam int q, @RequestParam Map<String, String> campos,
                  RedirectAttributes ra) {
        var p = periodo(mes, q);
        try {
            escala.salvar(p, campos);
            ra.addFlashAttribute("ok", "Escala salva");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(p);
    }

    @PostMapping("/painel/turnos")
    String novoTurno(@RequestParam String nome,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime entrada,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime saida,
                     @RequestParam int intervaloMinutos, @RequestParam(required = false) String mes,
                     @RequestParam(required = false) Integer q, RedirectAttributes ra) {
        if (nome.isBlank() || nome.length() > 60) {
            ra.addFlashAttribute("erro", "Dê um nome ao turno (até 60 letras)");
        } else if (!saida.isAfter(entrada)) {
            ra.addFlashAttribute("erro", "A saída precisa ser depois da entrada");
        } else if (intervaloMinutos < 0 || intervaloMinutos > 240) {
            ra.addFlashAttribute("erro", "Intervalo entre 0 e 240 minutos");
        } else {
            turnos.save(new Turno(nome.trim(), entrada, saida, intervaloMinutos));
            ra.addFlashAttribute("ok", "Turno " + nome.trim() + " criado");
        }
        return voltar(periodo(mes, q));
    }

    @PostMapping("/painel/turnos/{id}/ativo")
    String alternarTurno(@PathVariable Long id, @RequestParam(required = false) String mes,
                         @RequestParam(required = false) Integer q, RedirectAttributes ra) {
        Turno t = turnos.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        t.setAtivo(!t.isAtivo());
        turnos.save(t);
        ra.addFlashAttribute("ok", "Turno " + t.getNome() + (t.isAtivo() ? " reativado" : " desativado (a escala já salva continua valendo)"));
        return voltar(periodo(mes, q));
    }

    private EscalaService.Periodo periodo(String mes, Integer q) {
        LocalDate hoje = LocalDate.now(relogio.withZone(PontoServidorApplication.FUSO));
        YearMonth m;
        try {
            m = mes == null || mes.isBlank() ? YearMonth.from(hoje) : YearMonth.parse(mes);
        } catch (DateTimeParseException e) {
            m = YearMonth.from(hoje);
        }
        int quinzena = q != null && q >= 0 && q <= 2 ? q
                : (m.equals(YearMonth.from(hoje)) && hoje.getDayOfMonth() > 15 ? 2 : 1);
        return new EscalaService.Periodo(m, quinzena);
    }

    private static String voltar(EscalaService.Periodo p) {
        return "redirect:/painel/escala?mes=" + p.mes() + "&q=" + p.quinzena();
    }
}
