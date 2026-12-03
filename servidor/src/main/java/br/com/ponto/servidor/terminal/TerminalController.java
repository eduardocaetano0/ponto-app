package br.com.ponto.servidor.terminal;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/** API usada pelo app do celular. Protegida pela chave do terminal (ver TerminalChaveFilter). */
@RestController
@RequestMapping("/api/terminal")
public class TerminalController {

    private final TerminalService service;

    public TerminalController(TerminalService service) {
        this.service = service;
    }

    public record Credenciais(@NotBlank @Pattern(regexp = "\\d{1,10}") String matricula,
                              @NotBlank @Pattern(regexp = "\\d{4}") String cpfInicio) {
    }

    public record MarcacaoDto(Long id, TipoMarcacao tipo, LocalDateTime dataHora, Instant recebidoEm) {
        static MarcacaoDto de(Marcacao m) {
            return new MarcacaoDto(m.getId(), m.getTipo(), m.getDataHora(), m.getRecebidoEm());
        }
    }

    public record Identificacao(String nome, String matricula, List<MarcacaoDto> marcacoesHoje) {
    }

    public record Registrada(MarcacaoDto marcacao, boolean repetida) {
    }

    @PostMapping("/identificar")
    public Identificacao identificar(@Valid @RequestBody Credenciais c) {
        Funcionario f = service.identificar(c.matricula(), c.cpfInicio());
        var hoje = service.ativasDoDia(f, service.hoje()).stream().map(MarcacaoDto::de).toList();
        return new Identificacao(f.getNome(), f.getMatricula(), hoje);
    }

    @PostMapping(path = "/marcacoes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Registrada> registrar(
            @RequestParam @Pattern(regexp = "\\d{1,10}") String matricula,
            @RequestParam @Pattern(regexp = "\\d{4}") String cpfInicio,
            @RequestParam TipoMarcacao tipo,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dataHora,
            @RequestParam @Pattern(regexp = "[A-Za-z0-9-]{8,64}") String idLocal,
            @RequestParam MultipartFile foto) throws IOException {
        if (foto.isEmpty() || !MediaType.IMAGE_JPEG_VALUE.equals(foto.getContentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie a foto em JPEG");
        }
        var r = service.registrar(matricula, cpfInicio, tipo, dataHora, idLocal, foto.getBytes());
        var corpo = new Registrada(MarcacaoDto.de(r.marcacao()), r.repetida());
        return ResponseEntity.status(r.repetida() ? HttpStatus.OK : HttpStatus.CREATED).body(corpo);
    }

    @PostMapping("/marcacoes/{id}/desfazer")
    public ResponseEntity<Void> desfazer(@PathVariable Long id, @Valid @RequestBody Credenciais c) {
        service.desfazer(id, c.matricula(), c.cpfInicio());
        return ResponseEntity.noContent().build();
    }
}
