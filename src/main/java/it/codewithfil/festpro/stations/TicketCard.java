package it.codewithfil.festpro.stations;

import java.time.Instant;
import java.util.List;

/** A ticket as a department screen or a waiter sees it. A counter sale has no table number. */
public record TicketCard(long id, Department department, long billId, Integer tableNumber, Integer counterNumber,
        Instant createdAt, String waiter, List<Line> lines) {

    public record Line(String name, int qty, String note, int voidedQty) {
    }

    /** The cards plus the server's clock, so screens can count waiting minutes without trusting their own. */
    public record Queue(Instant serverTime, List<TicketCard> tickets) {
    }
}
