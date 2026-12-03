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
import java.time.Duration;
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
            // Horas como número (fração de dia) em [h]:mm: a contabilidade consegue somar no Excel.
            CellStyle duracao = wb.createCellStyle();
            duracao.setDataFormat(wb.createDataFormat().getFormat("[h]:mm"));

            Sheet resumo = wb.createSheet("Resumo");
            linha(resumo, 0, cabecalho, "Matrícula", "Nome", "Horas no mês", "Atraso no mês", "Pendências");
            int r = 1;
            for (Espelho e : espelhos) {
                Row row = linha(resumo, r++, null, e.funcionario().getMatricula(), e.funcionario().getNome());
                horas(row, 2, e.total(), duracao);
                horas(row, 3, e.totalAtraso(), duracao);
                row.createCell(4).setCellValue(e.pendencias());
            }
            larguras(resumo, 5);

            for (Espelho e : espelhos) {
                var f = e.funcionario();
                Sheet aba = wb.createSheet(WorkbookUtil.createSafeSheetName(f.getMatricula() + " - " + f.getNome()));
                linha(aba, 0, cabecalho, f.getNome() + " (matrícula " + f.getMatricula() + ")");
                linha(aba, 1, null, "Mês: " + e.mes().getMonthValue() + "/" + e.mes().getYear(), "Total: " + fmt.horas(e.total()));

                linha(aba, 3, cabecalho, "Data", "Dia", "Escala", "Entrada", "Intervalo", "Retorno", "Saída", "Horas", "Atraso", "Ocorrência", "Pendência");
                int i = 4;
                for (Espelho.Dia d : e.dias()) {
                    Row row = linha(aba, i++, null, fmt.data(d.data()), fmt.diaSemana(d.data()),
                            d.escala() == null ? "" : d.escala().isFolga() ? "Folga" : d.escala().getTurno().getHorario(),
                            horaDe(d, TipoMarcacao.ENTRADA), horaDe(d, TipoMarcacao.INTERVALO),
                            horaDe(d, TipoMarcacao.RETORNO), horaDe(d, TipoMarcacao.SAIDA),
                            "", "",
                            d.ocorrencia() == null ? "" : d.ocorrencia().getTipo().getRotulo()
                                    + (d.ocorrencia().getObservacao() == null ? "" : " - " + d.ocorrencia().getObservacao()),
                            d.pendencia() == null ? "" : d.pendencia());
                    horas(row, 7, d.trabalhado(), duracao);
                    horas(row, 8, d.atraso(), duracao);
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
                                fmt.situacao(m), texto(m.getJustificativa()), texto(m.getAlteradoPor()),
                                texto(m.getFotoSha256()));
                    }
                }
                larguras(aba, 11);
            }
            wb.write(saida);
            return saida.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Escala no formato da planilha da loja: turnos nas linhas, dias nas colunas, nomes nas células. */
    public byte[] gerarEscala(EscalaService.Periodo p, List<EscalaService.LinhaTurno> linhas) {
        try (var wb = new XSSFWorkbook(); var saida = new ByteArrayOutputStream()) {
            Font negrito = wb.createFont();
            negrito.setBold(true);
            CellStyle cabecalho = wb.createCellStyle();
            cabecalho.setFont(negrito);
            cabecalho.setWrapText(true);
            CellStyle quebra = wb.createCellStyle();
            quebra.setWrapText(true);
            quebra.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.TOP);

            Sheet aba = wb.createSheet("Escala");
            var dias = p.dias();
            Row topo = aba.createRow(0);
            var c0 = topo.createCell(0);
            c0.setCellValue("Turno");
            c0.setCellStyle(cabecalho);
            for (int i = 0; i < dias.size(); i++) {
                var c = topo.createCell(i + 1);
                c.setCellValue(fmt.diaSemana(dias.get(i)) + "\n" + dias.get(i).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")));
                c.setCellStyle(cabecalho);
            }
            int r = 1;
            for (var l : linhas) {
                Row row = aba.createRow(r++);
                var t = row.createCell(0);
                t.setCellValue(l.folga() ? "FOLGA" : l.turno().getHorario() + "\n" + l.turno().getNome());
                t.setCellStyle(cabecalho);
                int maiorLista = 1;
                for (int i = 0; i < dias.size(); i++) {
                    List<String> nomes = l.nomes().get(dias.get(i));
                    var c = row.createCell(i + 1);
                    c.setCellValue(String.join("\n", nomes));
                    c.setCellStyle(quebra);
                    maiorLista = Math.max(maiorLista, nomes.size());
                }
                row.setHeightInPoints(Math.max(2, maiorLista) * 15f);
            }
            aba.setColumnWidth(0, 22 * 256);
            for (int i = 1; i <= dias.size(); i++) aba.setColumnWidth(i, 14 * 256);
            aba.createFreezePane(1, 1);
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


    private static String texto(String s) {
        return s == null ? "" : s;
    }

    private static Row linha(Sheet aba, int n, CellStyle estilo, String... valores) {
        Row row = aba.createRow(n);
        for (int c = 0; c < valores.length; c++) {
            var cel = row.createCell(c);
            cel.setCellValue(valores[c]);
            if (estilo != null) cel.setCellStyle(estilo);
        }
        return row;
    }

    /** Duração em fração de dia, que é como o Excel guarda horas. */
    private static void horas(Row row, int coluna, Duration d, CellStyle duracao) {
        var cel = row.createCell(coluna);
        cel.setCellValue(d.toMinutes() / 1440.0);
        cel.setCellStyle(duracao);
    }

    private static void larguras(Sheet aba, int colunas) {
        for (int c = 0; c < colunas; c++) aba.setColumnWidth(c, 18 * 256);
    }
}
