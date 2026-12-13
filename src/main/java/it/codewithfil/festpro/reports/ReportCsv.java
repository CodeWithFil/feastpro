package it.codewithfil.festpro.reports;

import it.codewithfil.festpro.reports.ReportModel.DayReport;
import it.codewithfil.festpro.reports.ReportModel.FestivalReport;
import it.codewithfil.festpro.reports.ReportModel.ProductRow;
import it.codewithfil.festpro.reports.ReportModel.TakingsRow;
import it.codewithfil.festpro.reports.ReportModel.VoidRow;
import it.codewithfil.festpro.stations.Department;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The reports as CSV, with the sections one after the other, each with its own header row. */
@Component
class ReportCsv {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ZoneId zone;

    ReportCsv(@Value("${festpro.zone:Europe/Rome}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    byte[] day(DayReport report) {
        var csv = new CsvWriter().row("Riepilogo serata", date(report.day())).blank();
        csv.row("Prodotti").row("Reparto", "Prodotto", "Quantità", "Importo");
        for (var p : report.products()) {
            csv.row(department(p.department()), p.name(), String.valueOf(p.qty()), euros(p.cents()));
        }
        csv.blank().row("Incassi").row("Conti", "Righe", "Coperti", "Sconti", "Totale");
        takingsCells(csv, null, report.takings(), false);
        voids(csv, report.voids());
        return csv.bytes();
    }

    byte[] festival(FestivalReport report) {
        var csv = new CsvWriter().row("Report finale", report.festivalName()).blank();
        csv.row("Prodotti per giornata").row("Giornata", "Reparto", "Prodotto", "Quantità", "Importo");
        for (var p : report.products()) {
            csv.row(date(p.day()), department(p.department()), p.name(), String.valueOf(p.qty()), euros(p.cents()));
        }
        csv.blank().row("Totali per prodotto").row("Reparto", "Prodotto", "Quantità", "Importo");
        for (var p : report.productTotals()) {
            csv.row(department(p.department()), p.name(), String.valueOf(p.qty()), euros(p.cents()));
        }
        csv.blank().row("Totali per reparto").row("Reparto", "Quantità", "Importo");
        for (ProductRow p : report.departmentTotals()) {
            csv.row(department(p.department()), String.valueOf(p.qty()), euros(p.cents()));
        }
        csv.blank().row("Incassi per giornata").row("Giornata", "Conti", "Righe", "Coperti", "Sconti", "Totale");
        for (var t : report.takingsByDay()) {
            takingsCells(csv, date(t.day()), t, true);
        }
        var total = report.takings();
        csv.row("Totale", String.valueOf(total.bills()), euros(total.linesCents()), euros(total.coversCents()),
                euros(total.discountCents()), euros(total.totalCents()));
        voids(csv, report.voids());
        return csv.bytes();
    }

    private void takingsCells(CsvWriter csv, String day, TakingsRow t, boolean withDay) {
        if (withDay) {
            csv.row(day, String.valueOf(t.bills()), euros(t.linesCents()), euros(t.coversCents()),
                    euros(t.discountCents()), euros(t.totalCents()));
        } else {
            csv.row(String.valueOf(t.bills()), euros(t.linesCents()), euros(t.coversCents()),
                    euros(t.discountCents()), euros(t.totalCents()));
        }
    }

    private void voids(CsvWriter csv, List<VoidRow> voids) {
        csv.blank().row("Storni").row("Ora", "Reparto", "Prodotto", "Quantità", "Importo", "Motivo");
        for (var v : voids) {
            csv.row(DATE_TIME.format(v.at().atZone(zone)), department(v.department()), v.product(),
                    String.valueOf(v.qty()), euros(v.cents()), v.reason());
        }
    }

    private static String date(LocalDate day) {
        return day == null ? "" : DATE.format(day);
    }

    private static String department(Department department) {
        return department == Department.KITCHEN ? "Cucina" : "Bar";
    }

    /** Cents as euros with a decimal comma, without a float anywhere. */
    static String euros(int cents) {
        int abs = Math.abs(cents);
        return (cents < 0 ? "-" : "") + abs / 100 + "," + String.format("%02d", abs % 100);
    }
}
