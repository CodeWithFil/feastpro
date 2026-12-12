package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.stations.Department;
import java.time.Instant;
import java.util.List;

/**
 * What a client sees of a bill: its lines come from the orders, the total is computed by the server
 * (lines minus voids, plus covers, minus discount). A counter sale has no table and a counter number.
 */
public record BillView(long id, Long tableId, Integer tableNumber, Integer counterNumber, BillStatus status,
        int covers, int coverCents, int discountCents, int totalCents, int pendingTickets, List<OrderView> orders) {

    public record OrderView(long id, Instant createdAt, List<TicketView> tickets) {
    }

    public record TicketView(long id, Department department, TicketStatus status, List<LineView> lines) {
    }

    public record LineView(long id, String name, int priceCents, int qty, String note, int voidedQty) {

        public int remaining() {
            return qty - voidedQty;
        }
    }

    /** Lines minus voids, in cents. */
    public static int linesTotal(List<OrderView> orders) {
        return orders.stream().flatMap(o -> o.tickets().stream()).flatMap(t -> t.lines().stream())
                .mapToInt(l -> l.priceCents() * l.remaining()).sum();
    }

    /** Tickets still to be delivered, not counting those whose lines are all voided. */
    public static int pendingTickets(List<OrderView> orders) {
        return (int) orders.stream().flatMap(o -> o.tickets().stream())
                .filter(t -> t.status() == TicketStatus.PENDING && t.lines().stream().anyMatch(l -> l.remaining() > 0))
                .count();
    }
}
