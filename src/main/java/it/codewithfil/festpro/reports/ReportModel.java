package it.codewithfil.festpro.reports;

import it.codewithfil.festpro.stations.Department;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** What the reports return. Amounts are in cents; a null day means a total over the whole festival. */
public final class ReportModel {

    private ReportModel() {
    }

    /** Quantity net of voids, at the price fixed when the order was sent. */
    public record ProductRow(LocalDate day, Department department, long productId, String name, int qty, int cents) {
    }

    /** Paid bills: total = linesCents + coversCents - discountCents. */
    public record TakingsRow(LocalDate day, int bills, int linesCents, int coversCents, int discountCents,
            int totalCents) {
    }

    public record VoidRow(LocalDate day, Department department, String product, int qty, int cents, String reason,
            Instant at) {
    }

    public record DayReport(LocalDate day, List<ProductRow> products, TakingsRow takings, List<VoidRow> voids) {
    }

    /** Department totals use productId 0 and the department name as the name. */
    public record FestivalReport(long festivalId, String festivalName, List<ProductRow> products,
            List<ProductRow> productTotals, List<ProductRow> departmentTotals, List<TakingsRow> takingsByDay,
            TakingsRow takings, List<VoidRow> voids) {
    }
}
