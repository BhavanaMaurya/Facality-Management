package com.checkats.report;

import java.util.List;

/** A titled table of text cells, written out by {@link TableExporter}. */
public record ReportTable(String title, String subtitle, List<String> headers, List<List<String>> rows) {
}
