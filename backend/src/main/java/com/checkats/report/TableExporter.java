package com.checkats.report;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Writes a {@link ReportTable} as CSV, Excel (.xlsx) or PDF. */
public final class TableExporter {

    private static final Color HEADER_FILL = new Color(0xCC, 0xFB, 0xF1);

    private TableExporter() {
    }

    /** UTF-8 with a byte-order mark so Excel shows non-ASCII names correctly. */
    public static byte[] csv(ReportTable table) {
        StringBuilder out = new StringBuilder("﻿");
        appendCsvRow(out, table.headers());
        for (List<String> row : table.rows()) {
            appendCsvRow(out, row);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] xlsx(ReportTable table) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(WorkbookUtil.createSafeSheetName(table.title()));
            CellStyle titleStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleStyle.setFont(titleFont);
            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_TURQUOISE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            int rowIndex = 0;
            Cell title = sheet.createRow(rowIndex++).createCell(0);
            title.setCellValue(table.title());
            title.setCellStyle(titleStyle);
            if (table.subtitle() != null) {
                sheet.createRow(rowIndex++).createCell(0).setCellValue(table.subtitle());
            }
            rowIndex++;
            int headerRow = rowIndex;
            writeRow(sheet.createRow(rowIndex++), table.headers(), headerStyle);
            for (List<String> values : table.rows()) {
                writeRow(sheet.createRow(rowIndex++), values, null);
            }
            sheet.createFreezePane(0, headerRow + 1);
            for (int column = 0; column < table.headers().size(); column++) {
                sheet.autoSizeColumn(column);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Landscape A4; wide tables (such as a month grid) shrink the font to fit. */
    public static byte[] pdf(ReportTable table) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 24, 24, 28, 28);
        PdfWriter.getInstance(document, out);
        document.open();
        document.add(new Paragraph(table.title(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14)));
        if (table.subtitle() != null) {
            document.add(new Paragraph(table.subtitle(), FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY)));
        }
        document.add(new Paragraph(" "));

        int columns = table.headers().size();
        float fontSize = columns > 20 ? 6f : columns > 10 ? 7.5f : 9f;
        Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, fontSize);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, fontSize);
        PdfPTable pdfTable = new PdfPTable(columns);
        pdfTable.setWidthPercentage(100);
        pdfTable.setHeaderRows(1);
        if (columns > 10) {
            // The first columns hold names; the rest are short counts or day codes.
            float[] widths = new float[columns];
            for (int i = 0; i < columns; i++) {
                widths[i] = i == 0 ? 6f : i < 3 ? 3.5f : i == columns - 1 ? 2.4f : 1f;
            }
            pdfTable.setWidths(widths);
        }
        for (String header : table.headers()) {
            PdfPCell cell = new PdfPCell(new Phrase(header, headerFont));
            cell.setBackgroundColor(HEADER_FILL);
            cell.setPadding(3);
            pdfTable.addCell(cell);
        }
        for (List<String> row : table.rows()) {
            for (int column = 0; column < row.size(); column++) {
                String value = row.get(column);
                PdfPCell cell = new PdfPCell(new Phrase(value == null ? "" : value, cellFont));
                cell.setPadding(3);
                cell.setBorder(Rectangle.BOTTOM);
                cell.setBorderColor(Color.LIGHT_GRAY);
                if (columns > 10 && column >= 3) {
                    cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                }
                pdfTable.addCell(cell);
            }
        }
        if (table.rows().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("No data for these filters.", cellFont));
            empty.setColspan(columns);
            empty.setPadding(6);
            pdfTable.addCell(empty);
        }
        document.add(pdfTable);
        document.close();
        return out.toByteArray();
    }

    private static void writeRow(Row row, List<String> values, CellStyle style) {
        for (int i = 0; i < values.size(); i++) {
            Cell cell = row.createCell(i);
            String value = values.get(i);
            if (value != null && style == null && value.matches("-?\\d+(\\.\\d+)?") && value.length() < 12) {
                cell.setCellValue(Double.parseDouble(value));
            } else {
                cell.setCellValue(value == null ? "" : value);
            }
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
    }

    private static void appendCsvRow(StringBuilder out, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(csvCell(values.get(i)));
        }
        out.append("\r\n");
    }

    /** Quotes when needed, and defuses values a spreadsheet would run as a formula. */
    static String csvCell(String value) {
        if (value == null) {
            return "";
        }
        String safe = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 && !value.matches("-?\\d+(\\.\\d+)?")
                ? "'" + value : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
