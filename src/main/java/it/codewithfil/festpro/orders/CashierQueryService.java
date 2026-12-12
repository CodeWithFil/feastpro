package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.festival.BusinessDay;
import it.codewithfil.festpro.festival.FestivalService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lists for the cashier: the bills at work now, and the closed ones of a day. */
@Service
@Transactional(readOnly = true)
public class CashierQueryService {

    public record OpenRow(long id, Integer tableNumber, BillStatus status, int covers, int totalCents,
            int pendingTickets, Instant lastOrderAt) {
    }

    public record ArchiveRow(long id, Integer tableNumber, Integer counterNumber, BillStatus status, Instant closedAt,
            int totalCents) {
    }

    private final BillRepository bills;
    private final BillService billService;
    private final FestivalService festivals;
    private final BusinessDay days;
    private final Clock clock;

    CashierQueryService(BillRepository bills, BillService billService, FestivalService festivals, BusinessDay days,
            Clock clock) {
        this.bills = bills;
        this.billService = billService;
        this.festivals = festivals;
        this.days = days;
        this.clock = clock;
    }

    /** Bills not closed in the active festival. Those asking for the bill come first, then the oldest. */
    public List<OpenRow> open() {
        var festival = festivals.activeFestival();
        return bills.findByFestivalIdAndStatusIn(festival.getId(), BillStatus.NOT_CLOSED).stream()
                .sorted(Comparator.comparing((Bill b) -> b.getStatus() == BillStatus.BILL_REQUESTED ? 0 : 1)
                        .thenComparing(Bill::getOpenedAt).thenComparing(Bill::getId))
                .map(bill -> {
                    var view = billService.view(bill.getId(), true);
                    var last = view.orders().stream().map(BillView.OrderView::createdAt)
                            .max(Comparator.naturalOrder()).orElse(null);
                    return new OpenRow(bill.getId(), view.tableNumber(), view.status(), view.covers(),
                            view.totalCents(), view.pendingTickets(), last);
                }).toList();
    }

    /** Paid and cancelled bills of the active festival closed in a business day (today by default). */
    public List<ArchiveRow> archive(LocalDate day) {
        var festival = festivals.activeFestival();
        var wanted = day != null ? day : days.of(Instant.now(clock));
        return bills.findByFestivalIdAndStatusInAndClosedAtGreaterThanEqualAndClosedAtLessThanOrderByClosedAtDescIdDesc(
                festival.getId(), List.of(BillStatus.PAID, BillStatus.CANCELLED), days.start(wanted), days.end(wanted))
                .stream().map(bill -> {
                    var view = billService.view(bill.getId(), true);
                    return new ArchiveRow(bill.getId(), view.tableNumber(), view.counterNumber(), bill.getStatus(),
                            bill.getClosedAt(), view.totalCents());
                }).toList();
    }
}
