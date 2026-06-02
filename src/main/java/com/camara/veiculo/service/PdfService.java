package com.camara.veiculo.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;

import org.springframework.stereotype.Service;

import com.camara.veiculo.dto.response.FormularioResponseDTO;
import com.camara.veiculo.dto.response.VeiculoResponseDTO;
import com.camara.veiculo.exception.ResourceNotFoundException;
import com.camara.veiculo.repository.VeiculoRepository;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PdfService {

    private final FormularioService formularioService;
    private final VeiculoRepository veiculoRepository;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final DeviceRgb AZUL_ESCURO = new DeviceRgb(30, 58, 138);
    private static final DeviceRgb AZUL_MEDIO  = new DeviceRgb(37, 99, 235);
    private static final DeviceRgb AZUL_CLARO  = new DeviceRgb(219, 234, 254);
    private static final DeviceRgb CINZA_LINHA = new DeviceRgb(243, 244, 246);
    private static final DeviceRgb CINZA_TEXTO = new DeviceRgb(75, 85, 99);
    private static final DeviceRgb BRANCO      = new DeviceRgb(255, 255, 255);

    public byte[] gerarRelatorio(Long veiculoId, int ano, Integer mes) {

        VeiculoResponseDTO veiculo = veiculoRepository.findById(veiculoId)
            .map(VeiculoResponseDTO::fromEntity)
            .orElseThrow(() -> new ResourceNotFoundException("Veículo não encontrado com id: " + veiculoId));

        List<FormularioResponseDTO> formularios = formularioService.buscarPorPeriodo(veiculoId, ano, mes);

        String periodo = mes != null
            ? String.format("%02d/%d", mes, ano)
            : String.valueOf(ano);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        try (PdfWriter writer = new PdfWriter(outputStream);
             PdfDocument pdf = new PdfDocument(writer);
             Document document = new Document(pdf, PageSize.A4.rotate())) {

            document.setMargins(36, 36, 36, 36);

            // CABEÇALHO
            Table header = new Table(UnitValue.createPercentArray(new float[]{1}))
                .useAllAvailableWidth()
                .setMarginBottom(4);

            Cell headerCell = new Cell()
                .setBackgroundColor(AZUL_ESCURO)
                .setPadding(18)
                .setBorder(Border.NO_BORDER);

            headerCell.add(new Paragraph("CÂMARA MUNICIPAL")
                .setFontColor(BRANCO)
                .setBold()
                .setFontSize(18)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginBottom(2));

            headerCell.add(new Paragraph("Controle de Uso de Veículos Institucionais")
                .setFontColor(new DeviceRgb(191, 219, 254))
                .setFontSize(11)
                .setTextAlignment(TextAlignment.CENTER));

            header.addCell(headerCell);
            document.add(header);

            // FAIXA AZUL MÉDIO
            Table subHeader = new Table(UnitValue.createPercentArray(new float[]{1}))
                .useAllAvailableWidth()
                .setMarginBottom(16);

            Cell subCell = new Cell()
                .setBackgroundColor(AZUL_MEDIO)
                .setPaddingTop(8)
                .setPaddingBottom(8)
                .setPaddingLeft(18)
                .setPaddingRight(18)
                .setBorder(Border.NO_BORDER);

            subCell.add(new Paragraph("RELATÓRIO DE USO — " + periodo)
                .setFontColor(BRANCO)
                .setBold()
                .setFontSize(10)
                .setTextAlignment(TextAlignment.CENTER));

            subHeader.addCell(subCell);
            document.add(subHeader);

            // INFO DO VEÍCULO
            Table infoVeiculo = new Table(UnitValue.createPercentArray(new float[]{1, 1}))
                .useAllAvailableWidth()
                .setMarginBottom(20);

            Cell labelVeiculo = new Cell()
                .setBorderLeft(new SolidBorder(AZUL_MEDIO, 3))
                .setBorderTop(Border.NO_BORDER)
                .setBorderRight(Border.NO_BORDER)
                .setBorderBottom(Border.NO_BORDER)
                .setBackgroundColor(AZUL_CLARO)
                .setPadding(10);

            labelVeiculo.add(new Paragraph("VEÍCULO")
                .setFontColor(AZUL_ESCURO)
                .setBold()
                .setFontSize(8));
            labelVeiculo.add(new Paragraph(veiculo.nome())
                .setFontColor(AZUL_ESCURO)
                .setBold()
                .setFontSize(13));

            Cell labelPlaca = new Cell()
                .setBorder(Border.NO_BORDER)
                .setBackgroundColor(AZUL_CLARO)
                .setPadding(10);

            labelPlaca.add(new Paragraph("PLACA")
                .setFontColor(AZUL_ESCURO)
                .setBold()
                .setFontSize(8));
            labelPlaca.add(new Paragraph(veiculo.placa())
                .setFontColor(AZUL_ESCURO)
                .setBold()
                .setFontSize(13));

            infoVeiculo.addCell(labelVeiculo);
            infoVeiculo.addCell(labelPlaca);
            document.add(infoVeiculo);

            // TABELA DE REGISTROS
            float[] colunas = {1.8f, 1.8f, 2f, 1.5f, 2.5f, 1.2f, 1.5f, 1.8f, 1.8f};
            Table tabela = new Table(UnitValue.createPercentArray(colunas))
                .useAllAvailableWidth()
                .setMarginBottom(16);

            String[] cabecalhos = {
                "SAÍDA", "RETORNO PREVISTO", "REQUISITANTE",
                "CARGO", "ITINERÁRIO", "ODÔMETRO", "OBSERVAÇÃO",
                "ASSINATURA", "NOTA ADMINISTRATIVA"
            };

            for (String cab : cabecalhos) {
                tabela.addHeaderCell(new Cell()
                    .add(new Paragraph(cab)
                        .setBold()
                        .setFontSize(8)
                        .setFontColor(BRANCO))
                    .setBackgroundColor(AZUL_ESCURO)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setVerticalAlignment(VerticalAlignment.MIDDLE)
                    .setPadding(7)
                    .setBorder(Border.NO_BORDER));
            }

            for (int i = 0; i < formularios.size(); i++) {
                FormularioResponseDTO f = formularios.get(i);
                DeviceRgb corLinha = (i % 2 == 0) ? BRANCO : CINZA_LINHA;

                tabela.addCell(celulaTabela(formatarData(f.dataSaida()), corLinha, 8));
                tabela.addCell(celulaTabela(formatarData(f.dataRetornoPrevista()), corLinha, 8));
                tabela.addCell(celulaTabela(f.requisitante(), corLinha, 8));
                tabela.addCell(celulaTabela(f.cargo(), corLinha, 8));
                tabela.addCell(celulaTabela(f.itinerario(), corLinha, 8));
                tabela.addCell(celulaTabela(f.odometroSaida() + " km", corLinha, 8));
                tabela.addCell(celulaTabela(f.observacao() != null ? f.observacao() : "—", corLinha, 8));

                // Assinatura
                Cell celulaAssinatura = new Cell()
                    .setBackgroundColor(corLinha)
                    .setPadding(4)
                    .setBorder(Border.NO_BORDER)
                    .setVerticalAlignment(VerticalAlignment.MIDDLE);

                if (f.assinatura() != null && !f.assinatura().isBlank()) {
                    try {
                        String base64 = f.assinatura().contains(",")
                            ? f.assinatura().split(",")[1]
                            : f.assinatura();
                        byte[] imagemBytes = Base64.getDecoder().decode(base64);
                        Image assinaturaImg = new Image(ImageDataFactory.create(imagemBytes))
                            .setMaxWidth(80)
                            .setMaxHeight(30);
                        celulaAssinatura.add(assinaturaImg);
                    } catch (Exception e) {
                        celulaAssinatura.add(new Paragraph("—").setFontSize(8).setFontColor(CINZA_TEXTO));
                    }
                } else {
                    celulaAssinatura.add(new Paragraph("—").setFontSize(8).setFontColor(CINZA_TEXTO));
                }

                tabela.addCell(celulaAssinatura);

                // Nota administrativa
                tabela.addCell(celulaTabela(
                    f.notaAdmin() != null && !f.notaAdmin().isBlank() ? f.notaAdmin() : "—",
                    corLinha,
                    8
                ));
            }

            document.add(tabela);

            // RODAPÉ
            Table rodape = new Table(UnitValue.createPercentArray(new float[]{1, 1}))
                .useAllAvailableWidth();

            Cell totalCell = new Cell()
                .setBorder(Border.NO_BORDER)
                .setPaddingTop(4);

            totalCell.add(new Paragraph("Total de registros: " + formularios.size())
                .setFontColor(CINZA_TEXTO)
                .setBold()
                .setFontSize(9));

            Cell dataCell = new Cell()
                .setBorder(Border.NO_BORDER)
                .setPaddingTop(4);

            dataCell.add(new Paragraph("Gerado em: " + LocalDateTime.now().format(FORMATTER))
                .setFontColor(CINZA_TEXTO)
                .setFontSize(9)
                .setTextAlignment(TextAlignment.RIGHT));

            rodape.addCell(totalCell);
            rodape.addCell(dataCell);
            document.add(rodape);

            Table linha = new Table(UnitValue.createPercentArray(new float[]{1}))
                .useAllAvailableWidth()
                .setMarginTop(8);

            linha.addCell(new Cell()
                .setHeight(2)
                .setBackgroundColor(AZUL_ESCURO)
                .setBorder(Border.NO_BORDER));

            document.add(linha);

            document.add(new Paragraph("Câmara Municipal — Sistema de Controle de Veículos Institucionais")
                .setFontColor(CINZA_TEXTO)
                .setFontSize(8)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(4));

            document.add(new Paragraph("As informações de odômetro e observações do veículo são de responsabilidade do solicitante.")
                .setFontColor(CINZA_TEXTO)
                .setFontSize(7)
                .setItalic()
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(2));

        } catch (Exception e) {
            throw new RuntimeException("Erro ao gerar relatório PDF: " + e.getMessage(), e);
        }

        return outputStream.toByteArray();
    }

    private Cell celulaTabela(String texto, DeviceRgb corFundo, float fontSize) {
        return new Cell()
            .add(new Paragraph(texto).setFontSize(fontSize).setFontColor(CINZA_TEXTO))
            .setBackgroundColor(corFundo)
            .setPadding(6)
            .setBorder(Border.NO_BORDER)
            .setVerticalAlignment(VerticalAlignment.MIDDLE);
    }

    private String formatarData(LocalDateTime data) {
        return data != null ? data.format(FORMATTER) : "—";
    }
}