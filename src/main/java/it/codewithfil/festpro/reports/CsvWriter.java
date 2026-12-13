package it.codewithfil.festpro.reports;

import java.nio.charset.StandardCharsets;

/**
 * Builds a CSV that Italian Excel opens as it is: UTF-8 with a BOM, ";" between fields, CRLF at line ends. Text
 * that starts with = + - or @ gets a leading apostrophe so a spreadsheet never reads it as a formula.
 */
final class CsvWriter {

    private final StringBuilder out = new StringBuilder("\uFEFF");

    CsvWriter row(String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                out.append(';');
            }
            out.append(field(cells[i]));
        }
        out.append("\r\n");
        return this;
    }

    /** An empty line, between two sections. */
    CsvWriter blank() {
        out.append("\r\n");
        return this;
    }

    byte[] bytes() {
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String field(String value) {
        if (value == null) {
            return "";
        }
        var text = value;
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(";") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
