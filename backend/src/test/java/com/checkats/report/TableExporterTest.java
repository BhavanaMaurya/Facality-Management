package com.checkats.report;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TableExporterTest {

    private final ReportTable table = new ReportTable("Attendance summary", "All departments",
            List.of("Name", "Present", "Remark"),
            List.of(List.of("Rao, Anil", "12", "said \"hi\""), List.of("=HYPERLINK(\"x\")", "3", "-")));

    @Test
    void csvQuotesAndDefusesFormulas() {
        String csv = new String(TableExporter.csv(table), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Name,Present,Remark\r\n");
        assertThat(csv).contains("\"Rao, Anil\",12,\"said \"\"hi\"\"\"");
        assertThat(csv).contains("\"'=HYPERLINK(\"\"x\"\")\",3,'-");
        assertThat(TableExporter.csvCell("-5")).isEqualTo("-5");
    }

    @Test
    void excelAndPdfAreProduced() {
        byte[] xlsx = TableExporter.xlsx(table);
        assertThat(xlsx).startsWith((byte) 'P', (byte) 'K');
        byte[] pdf = TableExporter.pdf(table);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}
