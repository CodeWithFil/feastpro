package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditLog;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.InvalidConfigException;
import it.codewithfil.festpro.tables.DiningTableRepository;
import it.codewithfil.festpro.realtime.ChangeEvent;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BillService {

    private final BillRepository bills;
    private final DiningTableRepository tables;
    private final FestivalService festivals;
    private final Clock clock;
    private final CustomerOrderRepository orderRepository;
    private final OrderService orderService;
    private final ApplicationEventPublisher events;
    private final AuditLog audit;

    BillService(BillRepository bills, DiningTableRepository tables, FestivalService festivals, Clock clock,
            CustomerOrderRepository orderRepository, OrderService orderService, ApplicationEventPublisher events,
            AuditLog audit) {
        this.events = events;
        this.audit = audit;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.bills = bills;
        this.tables = tables;
        this.festivals = festivals;
        this.clock = clock;
    }

    /** Opens a bill on a free table of the active festival. */
    public Bill open(long waiterId, long tableId, int covers) {
        var festival = festivals.activeFestival();
        // The table row is locked, so two waiters opening the same table take turns.
        var table = tables.lockById(tableId).filter(t -> t.getFestivalId() == festival.getId())
                .orElseThrow(() -> new ConfigNotFoundException("Tavolo non trovato."));
        if (covers < 1 || covers > table.getSeats()) {
            throw new InvalidConfigException("I coperti vanno da 1 a " + table.getSeats() + ".");
        }
        if (bills.existsByTableIdAndStatusIn(tableId, BillStatus.NOT_CLOSED)) {
            throw new ConfigConflictException("Il tavolo è già aperto.");
        }
        var bill = bills.saveAndFlush(new Bill(festival.getId(), tableId, covers, festival.getCoverCents(), waiterId,
                Instant.now(clock)));
        tablesChanged();
        return bill;
    }

    /** A bill as a client sees it. Waiters only see bills that are not closed. */
    @Transactional(readOnly = true)
    public BillView view(long billId, boolean seesClosed) {
        var bill = bills.findById(billId).filter(b -> seesClosed || b.getStatus().isNotClosed())
                .orElseThrow(() -> new ConfigNotFoundException("Conto non trovato."));
        var number = bill.getTableId() == null ? null
                : tables.findById(bill.getTableId()).map(t -> t.getNumber()).orElse(null);
        var orders = orderService.viewsOf(billId);
        int total = BillView.linesTotal(orders) + bill.getCovers() * bill.getCoverCentsSnapshot()
                - bill.getDiscountCents();
        return new BillView(bill.getId(), bill.getTableId(), number, bill.getCounterNumber(), bill.getStatus(),
                bill.getCovers(), bill.getCoverCentsSnapshot(), bill.getDiscountCents(), total,
                BillView.pendingTickets(orders), orders);
    }

    /** Waiters can only raise the covers; the cashier can also lower them. */
    public Bill changeCovers(Role role, long billId, int covers) {
        var bill = lockNotClosed(billId);
        int seats = bill.getTableId() == null ? 99
                : tables.findById(bill.getTableId()).map(t -> t.getSeats()).orElse(99);
        if (covers < 1 || covers > seats) {
            throw new InvalidConfigException("I coperti vanno da 1 a " + seats + ".");
        }
        if (covers < bill.getCovers() && role == Role.WAITER) {
            throw new ConfigConflictException("Solo la cassa può ridurre i coperti.");
        }
        bill.setCovers(covers);
        ensureDiscountFits(bill);
        var saved = bills.saveAndFlush(bill);
        tablesChanged();
        return saved;
    }

    /** The waiter tells the cashier that the table asks for the bill. Repeating it changes nothing. */
    public void requestBill(long billId) {
        var bill = lockNotClosed(billId);
        bill.setStatus(BillStatus.BILL_REQUESTED);
        bills.saveAndFlush(bill);
        tablesChanged();
    }

    /** Moves a bill to a free table of the same festival. */
    public void move(long billId, long tableId) {
        var bill = lockNotClosed(billId);
        var target = tables.lockById(tableId).filter(t -> t.getFestivalId() == bill.getFestivalId())
                .orElseThrow(() -> new ConfigNotFoundException("Tavolo non trovato."));
        if (bills.existsByTableIdAndStatusIn(target.getId(), BillStatus.NOT_CLOSED)) {
            throw new ConfigConflictException("Il tavolo è già occupato.");
        }
        bill.moveTo(target.getId());
        bills.saveAndFlush(bill);
        tablesChanged();
    }

    /**
     * Cancels a bill opened by mistake. A waiter can only cancel a bill without orders; the cashier can also
     * cancel one whose lines are all voided.
     */
    public void cancel(Role role, long userId, long billId) {
        var bill = lockNotClosed(billId);
        if (orderRepository.existsByBillId(billId)) {
            if (role == Role.WAITER) {
                throw new ConfigConflictException("Il conto ha degli ordini: serve la cassa per stornarli.");
            }
            boolean live = orderService.viewsOf(billId).stream().flatMap(o -> o.tickets().stream())
                    .flatMap(t -> t.lines().stream()).anyMatch(l -> l.remaining() > 0);
            if (live) {
                throw new ConfigConflictException("Ci sono righe da stornare prima di annullare il conto.");
            }
        }
        bill.close(BillStatus.CANCELLED, userId, Instant.now(clock));
        bills.saveAndFlush(bill);
        audit.record(AuditAction.BILL_CANCELLED, userId, "conto " + billId);
        tablesChanged();
    }

    /** Marks the bill as paid and frees the table. Returns how many tickets are still to be delivered. */
    public int close(long userId, long billId) {
        var bill = lockNotClosed(billId);
        bill.close(BillStatus.PAID, userId, Instant.now(clock));
        bills.saveAndFlush(bill);
        var orders = orderService.viewsOf(billId);
        int total = BillView.linesTotal(orders) + bill.getCovers() * bill.getCoverCentsSnapshot()
                - bill.getDiscountCents();
        audit.record(AuditAction.BILL_CLOSED, userId, "conto " + billId + ", totale " + total + " centesimi");
        tablesChanged();
        return BillView.pendingTickets(orders);
    }

    /** The discount is an amount in cents, from 0 up to lines plus covers. */
    public void setDiscount(long userId, long billId, int cents) {
        var bill = lockNotClosed(billId);
        if (cents < 0 || cents > gross(bill)) {
            throw new InvalidConfigException("Lo sconto va da 0 al totale del conto.");
        }
        bill.setDiscountCents(cents);
        bills.saveAndFlush(bill);
        audit.record(AuditAction.DISCOUNT_SET, userId, "conto " + billId + ", sconto " + cents + " centesimi");
        tablesChanged();
    }

    /** Takes a bill paid by mistake back to OPEN, if its table is still free. */
    public void reopen(long userId, long billId) {
        var bill = bills.lockById(billId).orElseThrow(() -> new ConfigNotFoundException("Conto non trovato."));
        if (bill.getStatus() != BillStatus.PAID) {
            throw new ConfigConflictException("Si riapre solo un conto pagato.");
        }
        if (bill.getTableId() == null) {
            throw new ConfigConflictException("Una vendita al banco non si riapre.");
        }
        tables.lockById(bill.getTableId());
        if (bills.existsByTableIdAndStatusIn(bill.getTableId(), BillStatus.NOT_CLOSED)) {
            throw new ConfigConflictException("Il tavolo è occupato.");
        }
        bill.reopen();
        bills.saveAndFlush(bill);
        audit.record(AuditAction.BILL_REOPENED, userId, "conto " + billId);
        tablesChanged();
    }

    /** Lines minus voids plus covers: the most a discount may take off. */
    int gross(Bill bill) {
        return BillView.linesTotal(orderService.viewsOf(bill.getId()))
                + bill.getCovers() * bill.getCoverCentsSnapshot();
    }

    void ensureDiscountFits(Bill bill) {
        if (bill.getDiscountCents() > gross(bill)) {
            throw new ConfigConflictException("Lo sconto supera il totale: riducilo prima.");
        }
    }

    private void tablesChanged() {
        events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TABLES, null));
    }

    private Bill lockNotClosed(long billId) {
        var bill = bills.lockById(billId).orElseThrow(() -> new ConfigNotFoundException("Conto non trovato."));
        if (!bill.getStatus().isNotClosed()) {
            throw new ConfigConflictException("Il conto è chiuso.");
        }
        return bill;
    }
}
