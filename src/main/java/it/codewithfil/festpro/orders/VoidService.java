package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditLog;
import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.InvalidConfigException;
import it.codewithfil.festpro.realtime.ChangeEvent;
import java.time.Clock;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Takes quantities off order lines. Roles are checked by the route: the cashier and above. */
@Service
@Transactional
public class VoidService {

    static final int MAX_REASON = 200;

    private final OrderLineRepository lines;
    private final DepartmentTicketRepository tickets;
    private final CustomerOrderRepository orders;
    private final BillRepository bills;
    private final LineVoidRepository voids;
    private final BillService billService;
    private final AuditLog audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    VoidService(OrderLineRepository lines, DepartmentTicketRepository tickets, CustomerOrderRepository orders,
            BillRepository bills, LineVoidRepository voids, BillService billService, AuditLog audit,
            ApplicationEventPublisher events, Clock clock) {
        this.lines = lines;
        this.tickets = tickets;
        this.orders = orders;
        this.bills = bills;
        this.voids = voids;
        this.billService = billService;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    public void voidLine(long userId, long lineId, VoidInput input) {
        var line = lines.findById(lineId).orElseThrow(() -> new ConfigNotFoundException("Riga non trovata."));
        var ticket = tickets.findById(line.getTicketId()).orElseThrow();
        var order = orders.findById(ticket.getOrderId()).orElseThrow();
        // The bill row is locked: voids and other changes to one bill take turns.
        var bill = bills.lockById(order.getBillId()).orElseThrow();
        if (!bill.getStatus().isNotClosed()) {
            throw new ConfigConflictException("Il conto è chiuso.");
        }
        var reason = input == null || input.reason() == null ? "" : input.reason().trim();
        if (reason.isEmpty() || reason.length() > MAX_REASON) {
            throw new InvalidConfigException("Il motivo serve, fino a " + MAX_REASON + " caratteri.");
        }
        int remaining = line.getQty() - voids.voidedByLine(java.util.List.of(lineId)).getOrDefault(lineId, 0);
        if (input.qty() < 1 || input.qty() > remaining) {
            throw new InvalidConfigException(remaining == 0 ? "La riga è già tutta stornata."
                    : "La quantità da stornare va da 1 a " + remaining + ".");
        }
        if (bill.getDiscountCents() > billService.gross(bill) - line.getPriceCentsSnapshot() * input.qty()) {
            throw new ConfigConflictException("Lo sconto supera il totale: riducilo prima.");
        }
        voids.saveAndFlush(new LineVoid(lineId, input.qty(), reason, userId, Instant.now(clock)));
        audit.record(AuditAction.LINE_VOIDED, userId,
                "conto " + bill.getId() + ", riga " + lineId + ", quantità " + input.qty());
        events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TABLES, null));
        events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TICKETS, ticket.getDepartment()));
    }
}
