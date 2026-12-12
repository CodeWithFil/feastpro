package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.festival.BusinessDay;
import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.FestivalRepository;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.InvalidConfigException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A sale at the counter: an order without a table, paid at once, numbered within the business day. */
@Service
@Transactional
public class CounterSaleService {

    /** `created` is false when the same attempt had already been stored. */
    public record Sale(BillView bill, boolean created) {
    }

    private final BillRepository bills;
    private final CustomerOrderRepository orders;
    private final FestivalService festivals;
    private final FestivalRepository festivalRows;
    private final OrderService orderService;
    private final BillService billService;
    private final BusinessDay days;
    private final Clock clock;

    CounterSaleService(BillRepository bills, CustomerOrderRepository orders, FestivalService festivals,
            FestivalRepository festivalRows, OrderService orderService, BillService billService, BusinessDay days,
            Clock clock) {
        this.bills = bills;
        this.orders = orders;
        this.festivals = festivals;
        this.festivalRows = festivalRows;
        this.orderService = orderService;
        this.billService = billService;
        this.days = days;
        this.clock = clock;
    }

    public Sale create(long cashierId, OrderInput input) {
        // The active festival row is locked before anything else is read, so a waiting sale sees the
        // numbers the one before it stored: counter sales take turns and the numbers stay in order.
        var festival = festivalRows.lockActive().orElseGet(festivals::activeFestival);
        var uuid = uuidOf(input);
        var existing = orders.findByClientUuid(uuid);
        if (existing.isPresent()) {
            var bill = bills.findById(existing.get().getBillId()).orElseThrow();
            if (bill.getTableId() != null) {
                throw new ConfigConflictException("Questo invio appartiene a un altro conto.");
            }
            return new Sale(billService.view(bill.getId(), true), false);
        }
        var now = Instant.now(clock);
        var day = days.of(now);
        var number = bills.lastCounterNumber(festival.getId(), day) + 1;
        var bill = bills.saveAndFlush(Bill.counterSale(festival.getId(), number, day, cashierId, now));
        // A refused order throws here and the bill goes with it: nothing is saved.
        orderService.submit(cashierId, bill.getId(), input);
        billService.close(cashierId, bill.getId());
        return new Sale(billService.view(bill.getId(), true), true);
    }

    private static String uuidOf(OrderInput input) {
        if (input == null || input.clientUuid() == null) {
            throw new InvalidConfigException("Manca l'identificativo dell'invio.");
        }
        try {
            return UUID.fromString(input.clientUuid()).toString();
        } catch (IllegalArgumentException e) {
            throw new InvalidConfigException("L'identificativo dell'invio non è valido.");
        }
    }
}
