package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.stations.Department;
import java.time.Instant;
import java.util.List;

/** What a client sees of a bill: its lines come from the orders, the total is computed by the server. */
public record BillView(long id, Long tableId, Integer tableNumber, BillStatus status, int covers, int coverCents,
        int discountCents, int totalCents, List<OrderView> orders) {

    public record OrderView(long id, Instant createdAt, List<TicketView> tickets) {
    }

    public record TicketView(long id, Department department, List<LineView> lines) {
    }

    public record LineView(long id, String name, int priceCents, int qty, String note) {
    }
}
