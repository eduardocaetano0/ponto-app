package br.com.ponto.servidor.painel;

import br.com.ponto.servidor.dominio.Marcacao;
import br.com.ponto.servidor.dominio.TipoMarcacao;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Planilha do mês: uma aba de resumo e uma aba por funcionário, com a folha e,
 * embaixo, todas as batidas com hora da foto, hora recebida no servidor e hash da foto (prova).
 */
@Service
public class PlanilhaService {

    private final Formatos fmt;

    public PlanilhaService(Formatos fmt) {
        this.fmt = fmt;
    }

    public byte[] gerar(List<Espelho> espelhos) {
        try (var wb = new XSSFWorkbook(); var saida = new ByteArrayOutputStream()) {
            Font negrito = wb.createFont();
            negrito.setBold(true);
            CellStyle cabecalho = wb.createCellStyle();
            cabecalho.setFont(negrito);

            Sheet resumo = wb.createSheet("Resumo");
            linha(resumo, 0, cabecalho, "Matrícula", "Nome", "Horas no mês", "Pendências");
            int r = 1;
            for (Espelho e : espelhos) {
                linha(resumo, r++, null, e.funcionario().getMatricula(), e.funcionario().getNome(),
                        fmt.horas(e.total()), String.valueOf(e.pendencias()));
            }
            larguras(resumo, 4);

            for (Espelho e : espelhos) {
                var f = e.funcionario();
                Sheet aba = wb.createSheet(WorkbookUtil.createSafeSheetName(f.getMatricula() + " - " + f.getNome()));
                linha(aba, 0, cabecalho, f.getNome() + " (matrícula " + f.getMatricula() + ")");
                linha(aba, 1, null, "Mês: " + e.mes().getMonthValue() + "/" + e.mes().getYear(), "Total: " + fmt.horas(e.total()));

                linha(aba, 3, cabecalho, "Data", "Dia", "Entrada", "Intervalo", "Retorno", "Saída", "Horas", "Ocorrência", "Pendência");
                int i = 4;
                for (Espelho.Dia d : e.dias()) {
                    linha(aba, i++, null, fmt.data(d.data()), fmt.diaSemana(d.data()),
                            horaDe(d, TipoMarcacao.ENTRADA), horaDe(d, TipoMarcacao.INTERVALO),
                            horaDe(d, TipoMarcacao.RETORNO), horaDe(d, TipoMarcacao.SAIDA),
                            fmt.horas(d.trabalhado()),
                            d.ocorrencia() == null ? "" : d.ocorrencia().getTipo().getRotulo()
                                    + (d.ocorrencia().getObservacao() == null ? "" : " - " + d.ocorrencia().getObservacao()),
                            d.pendencia() == null ? "" : d.pendencia());
                }

                i++;
                linha(aba, i++, cabecalho, "Todas as batidas (registro)");
                linha(aba, i++, cabecalho, "Data e hora da batida (foto)", "Tipo", "Recebido no servidor", "Origem",
                        "Situação", "Justificativa", "Alterado por", "Hash SHA-256 da foto");
                for (Espelho.Dia d : e.dias()) {
                    for (Marcacao m : d.historico()) {
                        linha(aba, i++, null, fmt.dataHora(m.getDataHora()), m.getTipo().getRotulo(),
                                fmt.recebido(m.getRecebidoEm()),
                                m.getOrigem() == Marcacao.Origem.TERMINAL ? "Terminal (com foto)" : "Ajuste do RH",
                                situacao(m.getSituacao()), texto(m.getJustificativa()), texto(m.getAlteradoPor()),
                                texto(m.getFotoSha256()));
                    }
                }
                larguras(aba, 9);
            }
            wb.write(saida);
            return saida.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private String horaDe(Espelho.Dia d, TipoMarcacao t) {
        Marcacao m = d.batida(t);
        if (m == null) return "";
        return fmt.hora(m.getDataHora()) + (m.getOrigem() == Marcacao.Origem.AJUSTE_RH ? " (ajuste)" : "");
    }

    static String situacao(Marcacao.Situacao s) {
        return switch (s) {
            case ATIVA -> "Vale";
            case DESFEITA -> "Desfeita pelo funcionário";
            case SUBSTITUIDA -> "Substituída pelo RH";
            case DESCONSIDERADA -> "Desconsiderada pelo RH";
        };
    }

    private static String texto(String s) {
        return s == null ? "" : s;
    }

    private static void linha(Sheet aba, int n, CellStyle estilo, String... valores) {
        Row row = aba.createRow(n);
        for (int c = 0; c < valores.length; c++) {
            var cel = row.createCell(c);
            cel.setCellValue(valores[c]);
            if (estilo != null) cel.setCellStyle(estilo);
        }
    }

    private static void larguras(Sheet aba, int colunas) {
        for (int c = 0; c < colunas; c++) aba.setColumnWidth(c, 18 * 256);
    }
}
