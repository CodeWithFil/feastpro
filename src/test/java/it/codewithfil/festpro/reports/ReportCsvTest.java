package it.codewithfil.festpro.reports;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.reports.ReportModel.DayReport;
import it.codewithfil.festpro.reports.ReportModel.FestivalReport;
import it.codewithfil.festpro.reports.ReportModel.ProductRow;
import it.codewithfil.festpro.reports.ReportModel.TakingsRow;
import it.codewithfil.festpro.reports.ReportModel.VoidRow;
import it.codewithfil.festpro.stations.Department;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportCsvTest {

    private static final LocalDate DAY = LocalDate.of(2027, 8, 1);
    private final ReportCsv csv = new ReportCsv("Europe/Rome");

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8).substring(1);
    }

    private static DayReport day(String productName) {
        return new DayReport(DAY, List.of(new ProductRow(DAY, Department.KITCHEN, 1, productName, 2, 1700),
                new ProductRow(DAY, Department.BAR, 2, "Acqua", 3, 0)),
                new TakingsRow(DAY, 1, 1700, 400, 300, 1800),
                List.of(new VoidRow(DAY, Department.KITCHEN, "Gnocchi", 1, 850, "freddo",
                        Instant.parse("2027-08-01T18:05:00Z"))));
    }

    @Test
    void euros_useCommaDecimal() {
        var out = text(csv.day(day("Gnocchi")));

        assertThat(out).contains("Cucina;Gnocchi;2;17,00").contains("Bar;Acqua;3;0,00");
    }

    @Test
    void sectionsHaveTheirHeaderRowAndABlankLineBetween() {
        var out = text(csv.day(day("Gnocchi")));

        assertThat(out).contains("\r\n\r\nProdotti\r\nReparto;Prodotto;Quantità;Importo\r\n")
                .contains("\r\n\r\nIncassi\r\nConti;Righe;Coperti;Sconti;Totale\r\n1;17,00;4,00;3,00;18,00\r\n")
                .contains("\r\n\r\nStorni\r\nOra;Reparto;Prodotto;Quantità;Importo;Motivo\r\n")
                .contains("01/08/2027 20:05;Cucina;Gnocchi;1;8,50;freddo");
    }

    @Test
    void productWithFormulaNameIsNeutralised() {
        assertThat(text(csv.day(day("=HYPERLINK(\"http://x\")")))).contains("Cucina;\"'=HYPERLINK(\"\"http://x\"\")\";2;17,00");
    }

    @Test
    void festival_hasPerDayTotalsDepartmentsAndTakingsByDay() {
        var report = new FestivalReport(1, "Sagra", List.of(new ProductRow(DAY, Department.BAR, 2, "Acqua", 3, 300)),
                List.of(new ProductRow(null, Department.BAR, 2, "Acqua", 3, 300)),
                List.of(new ProductRow(null, Department.BAR, 0, "BAR", 3, 300)),
                List.of(new TakingsRow(DAY, 1, 300, 0, 0, 300)), new TakingsRow(null, 1, 300, 0, 0, 300), List.of());

        var out = text(csv.festival(report));

        assertThat(out).contains("Report finale;Sagra").contains("Prodotti per giornata\r\nGiornata;Reparto;Prodotto;Quantità;Importo\r\n01/08/2027;Bar;Acqua;3;3,00")
                .contains("Totali per prodotto\r\nReparto;Prodotto;Quantità;Importo\r\nBar;Acqua;3;3,00")
                .contains("Totali per reparto\r\nReparto;Quantità;Importo\r\nBar;3;3,00")
                .contains("Incassi per giornata\r\nGiornata;Conti;Righe;Coperti;Sconti;Totale\r\n01/08/2027;1;3,00;0,00;0,00;3,00")
                .contains("Totale;1;3,00;0,00;0,00;3,00");
    }
}
