package it.codewithfil.festpro.tables;

import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.orders.Bill;
import it.codewithfil.festpro.orders.BillRepository;
import it.codewithfil.festpro.orders.BillStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The map of tables for the waiter's phone. Access: WAITER and above (rule for /api/** in SecurityConfig). */
@RestController
class TableMapController {

    enum State { FREE, OPEN, BILL_REQUESTED }

    record TableState(long id, int number, long areaId, String areaName, int seats, State state, Long billId,
            Integer covers) {
    }

    private final FestivalService festivals;
    private final TableService tables;
    private final BillRepository bills;

    TableMapController(FestivalService festivals, TableService tables, BillRepository bills) {
        this.festivals = festivals;
        this.tables = tables;
        this.bills = bills;
    }

    @GetMapping("/api/tables")
    @Transactional(readOnly = true)
    List<TableState> map() {
        long festivalId = festivals.activeFestival().getId();
        Map<Long, String> areaNames = tables.areas(festivalId).stream()
                .collect(Collectors.toMap(Area::getId, Area::getName));
        Map<Long, Bill> openBills = bills.findByFestivalIdAndStatusIn(festivalId, BillStatus.NOT_CLOSED).stream()
                .filter(b -> b.getTableId() != null)
                .collect(Collectors.toMap(Bill::getTableId, Function.identity()));
        return tables.tables(festivalId).stream()
                .sorted(Comparator.comparing((DiningTable t) -> areaNames.get(t.getAreaId()))
                        .thenComparingInt(DiningTable::getNumber))
                .map(t -> {
                    var bill = openBills.get(t.getId());
                    var state = bill == null ? State.FREE
                            : bill.getStatus() == BillStatus.OPEN ? State.OPEN : State.BILL_REQUESTED;
                    return new TableState(t.getId(), t.getNumber(), t.getAreaId(), areaNames.get(t.getAreaId()),
                            t.getSeats(), state, bill == null ? null : bill.getId(),
                            bill == null ? null : bill.getCovers());
                }).toList();
    }
}
