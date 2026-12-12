package it.codewithfil.festpro.stations;

import it.codewithfil.festpro.auth.User;
import it.codewithfil.festpro.auth.UserRepository;
import it.codewithfil.festpro.orders.Bill;
import it.codewithfil.festpro.orders.BillRepository;
import it.codewithfil.festpro.orders.CustomerOrder;
import it.codewithfil.festpro.orders.CustomerOrderRepository;
import it.codewithfil.festpro.orders.DepartmentTicket;
import it.codewithfil.festpro.orders.DepartmentTicketRepository;
import it.codewithfil.festpro.orders.LineVoidRepository;
import it.codewithfil.festpro.orders.OrderLine;
import it.codewithfil.festpro.orders.OrderLineRepository;
import it.codewithfil.festpro.orders.TicketStatus;
import it.codewithfil.festpro.tables.DiningTable;
import it.codewithfil.festpro.tables.DiningTableRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the cards of the tickets that are still to be delivered. */
@Service
@Transactional(readOnly = true)
public class TicketQueryService {

    private final DepartmentTicketRepository tickets;
    private final OrderLineRepository lines;
    private final CustomerOrderRepository orders;
    private final BillRepository bills;
    private final DiningTableRepository tables;
    private final UserRepository users;
    private final Clock clock;
    private final LineVoidRepository voids;

    TicketQueryService(DepartmentTicketRepository tickets, OrderLineRepository lines, CustomerOrderRepository orders,
            BillRepository bills, DiningTableRepository tables, UserRepository users, Clock clock,
            LineVoidRepository voids) {
        this.voids = voids;
        this.tickets = tickets;
        this.lines = lines;
        this.orders = orders;
        this.bills = bills;
        this.tables = tables;
        this.users = users;
        this.clock = clock;
    }

    public TicketCard.Queue queueOf(Department department) {
        return cards(tickets.findByStatusAndDepartmentOrderByCreatedAtAscIdAsc(TicketStatus.PENDING, department));
    }

    public TicketCard.Queue pending() {
        return cards(tickets.findByStatusOrderByCreatedAtAscIdAsc(TicketStatus.PENDING));
    }

    private TicketCard.Queue cards(List<DepartmentTicket> found) {
        var now = Instant.now(clock);
        if (found.isEmpty()) {
            return new TicketCard.Queue(now, List.of());
        }
        var allLines = lines.findByTicketIdInOrderByIdAsc(ids(found, DepartmentTicket::getId));
        var voided = voids.voidedByLine(allLines.stream().map(OrderLine::getId).toList());
        var linesByTicket = allLines.stream().collect(Collectors.groupingBy(OrderLine::getTicketId));
        var orderById = byId(orders.findAllById(ids(found, DepartmentTicket::getOrderId)), CustomerOrder::getId);
        var billById = byId(bills.findAllById(ids(orderById.values(), CustomerOrder::getBillId)), Bill::getId);
        var tableById = byId(tables.findAllById(billById.values().stream().map(Bill::getTableId)
                .filter(java.util.Objects::nonNull).toList()), DiningTable::getId);
        var waiterById = byId(users.findAllById(ids(orderById.values(), CustomerOrder::getWaiterId)), User::getId);

        var cards = found.stream().map(ticket -> {
            var order = orderById.get(ticket.getOrderId());
            var bill = billById.get(order.getBillId());
            var table = bill.getTableId() == null ? null : tableById.get(bill.getTableId());
            var waiter = waiterById.get(order.getWaiterId());
            var cardLines = linesByTicket.getOrDefault(ticket.getId(), List.of()).stream()
                    .map(l -> new TicketCard.Line(l.getNameSnapshot(), l.getQty(), l.getNote(),
                            voided.getOrDefault(l.getId(), 0))).toList();
            return new TicketCard(ticket.getId(), ticket.getDepartment(), bill.getId(),
                    table == null ? null : table.getNumber(), bill.getCounterNumber(), ticket.getCreatedAt(),
                    waiter == null ? "" : waiter.getUsername(), cardLines);
        }).filter(card -> card.lines().stream().anyMatch(l -> l.qty() > l.voidedQty())).toList();
        return new TicketCard.Queue(now, cards);
    }

    private static <T> List<Long> ids(Collection<T> items, Function<T, Long> id) {
        return items.stream().map(id).distinct().toList();
    }

    private static <T> Map<Long, T> byId(Collection<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
