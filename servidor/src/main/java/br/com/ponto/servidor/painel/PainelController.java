package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.PontoServidorApplication;
import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import br.com.ponto.servidor.dominio.MarcacaoRepository;
import br.com.ponto.servidor.dominio.OcorrenciaRepository;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import br.com.ponto.servidor.dominio.TipoOcorrencia;
import org.springframework.dao.DataIntegrityViolationException;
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
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Painel do RH: funcionários, folha do mês, ajustes, ocorrências, pendências e planilha. */
@Controller
public class PainelController {

    private final FuncionarioRepository funcionarios;
    private final MarcacaoRepository marcacoes;
    private final OcorrenciaRepository ocorrencias;
    private final EspelhoService espelhos;
    private final AjusteService ajustes;
    private final PlanilhaService planilha;
    private final Clock relogio;

    public PainelController(FuncionarioRepository funcionarios, MarcacaoRepository marcacoes,
                            OcorrenciaRepository ocorrencias, EspelhoService espelhos, AjusteService ajustes,
                            PlanilhaService planilha, Clock relogio) {
        this.funcionarios = funcionarios;
        this.marcacoes = marcacoes;
        this.ocorrencias = ocorrencias;
        this.espelhos = espelhos;
        this.ajustes = ajustes;
        this.planilha = planilha;
        this.relogio = relogio;
    }

    @GetMapping("/")
    String inicio() {
        return "redirect:/painel";
    }

    @GetMapping("/saude")
    @ResponseBody
    String saude() {
        return "ok";
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/painel")
    String painel(@RequestParam(required = false) String mes, Model model) {
        YearMonth m = mes(mes);
        model.addAttribute("mes", m);
        List<Espelho> todos = espelhos.montarTodos(m, hoje());
        model.addAttribute("espelhos", todos);
        model.addAttribute("totalPend", todos.stream().mapToLong(Espelho::pendencias).sum());
        model.addAttribute("funcionarios", funcionarios.findAllByOrderByNomeAsc());
        model.addAttribute("hoje", hoje());
        return "painel";
    }

    @PostMapping("/painel/funcionarios")
    String cadastrar(@RequestParam String matricula, @RequestParam String nome, @RequestParam String cpfInicio,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime jornadaEntrada,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime jornadaSaida,
                     @RequestParam(required = false) Integer jornadaIntervaloMinutos,
                     RedirectAttributes ra) {
        try {
            validarFuncionario(matricula, nome, cpfInicio);
            Funcionario novo = new Funcionario(matricula.trim(), nome.trim(), cpfInicio.trim());
            novo.setInicio(inicio == null ? hoje() : inicio);
            novo.setJornada(jornadaEntrada, jornadaSaida, jornadaIntervaloMinutos);
            funcionarios.save(novo);
            ra.addFlashAttribute("ok", "Funcionário " + nome.trim() + " cadastrado");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("erro", e.getMessage());
        } catch (DataIntegrityViolationException e) {
            ra.addFlashAttribute("erro", "Já existe um funcionário com a matrícula " + matricula);
        }
        return "redirect:/painel";
    }

    @PostMapping("/painel/funcionarios/{id}")
    String editar(@PathVariable Long id, @RequestParam String nome, @RequestParam String cpfInicio,
                  @RequestParam(defaultValue = "false") boolean ativo,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime jornadaEntrada,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime jornadaSaida,
                  @RequestParam(required = false) Integer jornadaIntervaloMinutos,
                  @RequestParam(required = false) String mes, RedirectAttributes ra) {
        Funcionario f = funcionario(id);
        tentar(ra, "Cadastro atualizado", () -> {
            validarFuncionario(f.getMatricula(), nome, cpfInicio);
            // Valida a jornada antes de mexer no resto: se estiver errada, nada é salvo.
            f.setJornada(jornadaEntrada, jornadaSaida, jornadaIntervaloMinutos);
            f.setNome(nome.trim());
            f.setCpfInicio(cpfInicio.trim());
            f.setAtivo(ativo);
            f.setInicio(inicio);
            funcionarios.save(f);
        });
        return voltarPainel(mes);
    }

    /** Caixinha "Ativo" ao lado do nome, na folha. */
    @PostMapping("/painel/funcionarios/{id}/ativo")
    String mudarAtivo(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean ativo,
                      @RequestParam(required = false) String mes, RedirectAttributes ra) {
        Funcionario f = funcionario(id);
        f.setAtivo(ativo);
        funcionarios.save(f);
        ra.addFlashAttribute("ok", f.getNome() + (ativo ? " está ativo" : " foi desativado"));
        return voltar(id, mes);
    }

    /** Só apaga cadastro feito por engano: quem tem batida ou ausência guarda o registro (lei: 5 anos) e só é desativado. */
    @PostMapping("/painel/funcionarios/{id}/excluir")
    String excluir(@PathVariable Long id, @RequestParam(required = false) String mes, RedirectAttributes ra) {
        Funcionario f = funcionario(id);
        if (marcacoes.existsByFuncionario(f) || ocorrencias.existsByFuncionario(f)) {
            ra.addFlashAttribute("erro", f.getNome() + " já tem batidas ou ausências: o registro de ponto precisa ser guardado."
                    + " Para tirar da lista, desmarque \"Ativo\".");
        } else {
            try {
                funcionarios.delete(f);
                ra.addFlashAttribute("ok", "Cadastro de " + f.getNome() + " excluído");
            } catch (DataIntegrityViolationException e) {
                // Cadastro antigo com linhas na tabela da escala (desativada): o banco não deixa apagar.
                ra.addFlashAttribute("erro", "Não deu para excluir " + f.getNome() + ". Desmarque \"Ativo\" para tirar da lista.");
            }
        }
        return voltarPainel(mes);
    }

    @GetMapping("/painel/funcionarios/{id}/folha")
    String folha(@PathVariable Long id, @RequestParam(required = false) String mes, Model model) {
        YearMonth m = mes(mes);
        Espelho e = espelhos.montar(funcionario(id), m, hoje());
        model.addAttribute("espelho", e);
        model.addAttribute("visiveis", diasVisiveis(m, hoje()));
        model.addAttribute("historico", e.dias().stream().flatMap(d -> d.historico().stream()).toList());
        model.addAttribute("mes", m);
        model.addAttribute("tiposMarcacao", TipoMarcacao.values());
        model.addAttribute("tiposOcorrencia", TipoOcorrencia.values());
        return "folha";
    }

    @PostMapping("/painel/funcionarios/{id}/batidas")
    String lancarBatida(@PathVariable Long id,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime hora,
                        @RequestParam TipoMarcacao tipo, @RequestParam String justificativa,
                        @RequestParam(required = false) String mes, Principal quem, RedirectAttributes ra) {
        tentar(ra, tipo.getRotulo() + " de " + data.getDayOfMonth() + "/" + data.getMonthValue() + " lançada",
                () -> ajustes.lancarBatida(funcionario(id), data.atTime(hora), tipo, justificativa, quem.getName()));
        return voltar(id, mes);
    }

    @PostMapping("/painel/marcacoes/{marcacaoId}/desconsiderar")
    String desconsiderar(@PathVariable Long marcacaoId, @RequestParam String justificativa,
                         @RequestParam(required = false) String mes, Principal quem, RedirectAttributes ra) {
        Long funcionarioId = dono(marcacaoId);
        tentar(ra, "Batida tirada da folha. Ela continua no histórico e pode voltar.",
                () -> ajustes.desconsiderar(marcacaoId, justificativa, quem.getName()));
        return voltar(funcionarioId, mes);
    }

    @PostMapping("/painel/marcacoes/{marcacaoId}/restaurar")
    String restaurar(@PathVariable Long marcacaoId, @RequestParam(required = false) String mes,
                     Principal quem, RedirectAttributes ra) {
        Long funcionarioId = dono(marcacaoId);
        tentar(ra, "Batida voltou para a folha", () -> ajustes.restaurar(marcacaoId, quem.getName()));
        return voltar(funcionarioId, mes);
    }

    @PostMapping("/painel/funcionarios/{id}/ocorrencias")
    String lancarOcorrencia(@PathVariable Long id,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                            @RequestParam TipoOcorrencia tipo, @RequestParam(required = false) String observacao,
                            @RequestParam(required = false) String mes, Principal quem, RedirectAttributes ra) {
        LocalDate fim = ate == null ? data : ate;
        if (fim.isBefore(data) || fim.isAfter(data.plusDays(62))) {
            ra.addFlashAttribute("erro", "Período inválido (máximo de 2 meses de uma vez)");
            return voltar(id, mes);
        }
        Funcionario f = funcionario(id);
        for (LocalDate d = data; !d.isAfter(fim); d = d.plusDays(1)) {
            ajustes.lancarOcorrencia(f, d, tipo, observacao, quem.getName());
        }
        ra.addFlashAttribute("ok", tipo.getRotulo() + " lançada");
        return voltar(id, mes);
    }

    @PostMapping("/painel/ocorrencias/{ocorrenciaId}/remover")
    String removerOcorrencia(@PathVariable Long ocorrenciaId, @RequestParam(required = false) String mes,
                             Principal quem, RedirectAttributes ra) {
        var oc = ajustes.removerOcorrencia(ocorrenciaId, quem.getName());
        ra.addFlashAttribute("ok", "Ocorrência removida");
        return voltar(oc.getFuncionario().getId(), mes);
    }

    @GetMapping("/painel/marcacoes/{marcacaoId}/foto")
    ResponseEntity<byte[]> foto(@PathVariable Long marcacaoId) {
        byte[] dados = marcacoes.fotoDe(marcacaoId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(dados);
    }

    @GetMapping("/painel/planilha")
    ResponseEntity<byte[]> baixarPlanilha(@RequestParam(required = false) String mes,
                                          @RequestParam(required = false) List<Long> ids) {
        YearMonth m = mes(mes);
        byte[] xlsx = planilha.gerar(selecionados(m, ids));
        String nome = "ponto-%d-%02d.xlsx".formatted(m.getYear(), m.getMonthValue());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nome).build().toString())
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }

    @GetMapping("/painel/relatorios")
    String relatorios(@RequestParam(required = false) String mes, Model model) {
        YearMonth m = mes(mes);
        model.addAttribute("mes", m);
        model.addAttribute("espelhos", espelhos.montarTodos(m, hoje()));
        return "relatorios";
    }

    /** Pendências e atrasos de todos no mês, numa lista só. */
    @GetMapping("/painel/relatorios/inconsistencias")
    String inconsistencias(@RequestParam(required = false) String mes, Model model) {
        YearMonth m = mes(mes);
        model.addAttribute("mes", m);
        model.addAttribute("espelhos", espelhos.montarTodos(m, hoje()));
        return "inconsistencias";
    }

    /** Espelho em massa para imprimir ou salvar em PDF pelo navegador: um funcionário por página. */
    @GetMapping("/painel/relatorios/espelho")
    String espelhoParaImprimir(@RequestParam(required = false) String mes,
                               @RequestParam(required = false) List<Long> ids, Model model) {
        YearMonth m = mes(mes);
        model.addAttribute("mes", m);
        model.addAttribute("espelhos", selecionados(m, ids));
        model.addAttribute("tiposMarcacao", TipoMarcacao.values());
        model.addAttribute("hoje", hoje());
        return "espelho-impressao";
    }

    /** Nenhum marcado = todos; marcados = só eles (inativos também), em ordem de nome. */
    private List<Espelho> selecionados(YearMonth m, List<Long> ids) {
        if (ids == null || ids.isEmpty()) return espelhos.montarTodos(m, hoje());
        return funcionarios.findAllById(ids).stream()
                .sorted(Comparator.comparing(Funcionario::getNome))
                .map(f -> espelhos.montar(f, m, hoje()))
                .toList();
    }

    /** Dias que aparecem com a folha recolhida: os 4 mais recentes até hoje (mês futuro: os 4 primeiros). */
    static Set<LocalDate> diasVisiveis(YearMonth mes, LocalDate hoje) {
        LocalDate fim = mes.atEndOfMonth().isBefore(hoje) ? mes.atEndOfMonth() : hoje;
        if (fim.isBefore(mes.atDay(1))) fim = mes.atDay(4);
        LocalDate inicio = fim.minusDays(3).isBefore(mes.atDay(1)) ? mes.atDay(1) : fim.minusDays(3);
        return inicio.datesUntil(fim.plusDays(1)).collect(Collectors.toSet());
    }

    private Long dono(Long marcacaoId) {
        return marcacoes.findById(marcacaoId).map(m -> m.getFuncionario().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Funcionario funcionario(Long id) {
        return funcionarios.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio.withZone(PontoServidorApplication.FUSO));
    }

    private YearMonth mes(String texto) {
        if (texto == null || texto.isBlank()) return YearMonth.from(hoje());
        try {
            return YearMonth.parse(texto);
        } catch (DateTimeParseException e) {
            return YearMonth.from(hoje());
        }
    }

    /** Faz a ação e deixa o aviso de "ok" (ou o motivo do erro de validação) para a próxima tela. */
    private static void tentar(RedirectAttributes ra, String ok, Runnable acao) {
        try {
            acao.run();
            ra.addFlashAttribute("ok", ok);
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("erro", e.getMessage());
        }
    }

    private static String voltarPainel(String mes) {
        return "redirect:/painel" + (mes == null || !mes.matches("\\d{4}-\\d{2}") ? "" : "?mes=" + mes);
    }

    private static String voltar(Long id, String mes) {
        return "redirect:/painel/funcionarios/" + id + "/folha" + (mes == null || !mes.matches("\\d{4}-\\d{2}") ? "" : "?mes=" + mes);
    }

    private static void validarFuncionario(String matricula, String nome, String cpfInicio) {
        if (matricula == null || !matricula.trim().matches("\\d{1,10}")) throw new IllegalArgumentException("Matrícula: só números, até 10 dígitos");
        if (nome == null || nome.isBlank() || nome.length() > 120) throw new IllegalArgumentException("Informe o nome");
        if (cpfInicio == null || !cpfInicio.trim().matches("\\d{4}")) throw new IllegalArgumentException("CPF: os 4 primeiros números");
    }
}
