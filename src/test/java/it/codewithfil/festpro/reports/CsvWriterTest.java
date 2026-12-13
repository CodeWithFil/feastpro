package it.codewithfil.festpro.reports;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CsvWriterTest {

    private static String text(CsvWriter csv) {
        return new String(csv.bytes(), StandardCharsets.UTF_8);
    }

    @Test
    void startsWithUtf8Bom() {
        var bytes = new CsvWriter().row("a").bytes();

        assertThat(bytes[0] & 0xff).isEqualTo(0xEF);
        assertThat(bytes[1] & 0xff).isEqualTo(0xBB);
        assertThat(bytes[2] & 0xff).isEqualTo(0xBF);
    }

    @Test
    void usesSemicolonAndCrlf() {
        assertThat(text(new CsvWriter().row("a", "b").row("c"))).isEqualTo("\uFEFFa;b\r\nc\r\n");
    }

    @Test
    void quotesFieldsWithSemicolonQuoteOrNewline() {
        assertThat(text(new CsvWriter().row("a;b", "c\nd", "e\"f"))).contains("\"a;b\";\"c\nd\";\"e\"\"f\"");
    }

    @Test
    void prefixesFormulaCharacters() {
        var csv = text(new CsvWriter().row("=1+1", "+x", "-x", "@x"));

        assertThat(csv).contains("'=1+1;'+x;'-x;'@x");
    }

    @Test
    void leavesPlainTextAndAccentsUntouched() {
        assertThat(text(new CsvWriter().row("Caffè", "12,50", "a-b"))).contains("Caffè;12,50;a-b");
    }

    @Test
    void blankLineSeparatesSections() {
        assertThat(text(new CsvWriter().row("a").blank().row("b"))).isEqualTo("\uFEFFa\r\n\r\nb\r\n");
    }

    @Test
    void nullBecomesEmptyField() {
        assertThat(text(new CsvWriter().row("a", null, "b"))).contains("a;;b");
    }
}
