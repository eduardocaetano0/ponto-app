package br.com.ponto.servidor.terminal;

import br.com.ponto.servidor.dominio.Funcionario;
import br.com.ponto.servidor.dominio.FuncionarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TerminalApiTest {

    private static final String CHAVE = "chave-teste";

    @Autowired MockMvc mvc;
    @Autowired FuncionarioRepository funcionarios;

    @BeforeEach
    void cadastro() {
        if (funcionarios.findByMatricula("0001").isEmpty()) {
            funcionarios.save(new Funcionario("0001", "Funcionário Teste", "1234"));
        }
    }

    private MockMultipartHttpServletRequestBuilder marcar(String tipo, String idLocal) {
        return marcar(tipo, idLocal, "1234");
    }

    private MockMultipartHttpServletRequestBuilder marcar(String tipo, String idLocal, String cpf) {
        var foto = new MockMultipartFile("foto", "foto.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{(byte) 0xFF, (byte) 0xD8, 1, 2, 3});
        return (MockMultipartHttpServletRequestBuilder) multipart("/api/terminal/marcacoes").file(foto)
                .param("matricula", "0001").param("cpfInicio", cpf).param("tipo", tipo)
                .param("dataHora", LocalDateTime.now(br.com.ponto.servidor.PontoServidorApplication.FUSO).truncatedTo(ChronoUnit.SECONDS).toString())
                .param("idLocal", idLocal)
                .header(TerminalChaveFilter.CABECALHO, CHAVE);
    }

    @Test
    void semChaveORecusado() throws Exception {
        mvc.perform(post("/api/terminal/identificar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"0001\",\"cpfInicio\":\"1234\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cpfErradoORecusado() throws Exception {
        mvc.perform(post("/api/terminal/identificar").contentType(MediaType.APPLICATION_JSON)
                        .header(TerminalChaveFilter.CABECALHO, CHAVE)
                        .content("{\"matricula\":\"0001\",\"cpfInicio\":\"9999\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reenvioDaFilaOfflineNaoDuplica() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(marcar("SAIDA", id)).andExpect(status().isCreated()).andExpect(jsonPath("$.repetida").value(false));
        mvc.perform(marcar("SAIDA", id)).andExpect(status().isOk()).andExpect(jsonPath("$.repetida").value(true));
        // reenvio com CPF errado não devolve a batida: confere quem é antes de olhar o idLocal
        mvc.perform(marcar("SAIDA", id, "9999")).andExpect(status().isForbidden());
        // outra Saída no mesmo dia, com outro id, é recusada
        mvc.perform(marcar("SAIDA", UUID.randomUUID().toString())).andExpect(status().isConflict());
    }

    @Test
    void painelExigeLogin() throws Exception {
        mvc.perform(get("/painel")).andExpect(status().is3xxRedirection());
    }
}
