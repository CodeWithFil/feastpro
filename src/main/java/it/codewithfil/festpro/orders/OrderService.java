package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.InvalidConfigException;
import it.codewithfil.festpro.menu.Category;
import it.codewithfil.festpro.menu.CategoryRepository;
import it.codewithfil.festpro.menu.Product;
import it.codewithfil.festpro.menu.ProductRepository;
import it.codewithfil.festpro.realtime.ChangeEvent;
import it.codewithfil.festpro.stations.Department;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrderService {

    static final int MAX_LINES = 100;
    static final int MAX_QTY = 99;
    static final int MAX_NOTE = 200;

    /** `created` is false when the same attempt had already been stored. */
    public record Result(CustomerOrder order, boolean created) {
    }

    private final BillRepository bills;
    private final CustomerOrderRepository orders;
    private final DepartmentTicketRepository tickets;
    private final OrderLineRepository lines;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final LineVoidRepository voids;

    OrderService(BillRepository bills, CustomerOrderRepository orders, DepartmentTicketRepository tickets,
            OrderLineRepository lines, ProductRepository products, CategoryRepository categories, Clock clock,
            ApplicationEventPublisher events, LineVoidRepository voids) {
        this.events = events;
        this.voids = voids;
        this.bills = bills;
        this.orders = orders;
        this.tickets = tickets;
        this.lines = lines;
        this.products = products;
        this.categories = categories;
        this.clock = clock;
    }

    /** Stores an order, or returns the one already stored for the same attempt. All or nothing. */
    public Result submit(long waiterId, long billId, OrderInput input) {
        var uuid = checkShape(input);
        // The bill row is locked: sends for one bill take turns, so a repeated send finds the first one.
        var bill = bills.lockById(billId).orElseThrow(() -> new ConfigNotFoundException("Conto non trovato."));
        var existing = orders.findByClientUuid(uuid);
        if (existing.isPresent()) {
            if (existing.get().getBillId() != billId) {
                throw new ConfigConflictException("Questo invio appartiene a un altro conto.");
            }
            return new Result(existing.get(), false);
        }
        if (!bill.getStatus().isNotClosed()) {
            throw new ConfigConflictException("Il conto è chiuso.");
        }

        var wanted = products.findAllById(input.lines().stream().map(OrderInput.LineInput::productId).distinct().toList())
                .stream().collect(Collectors.toMap(Product::getId, Function.identity()));
        var festivalOfCategory = categories.findAllById(wanted.values().stream().map(Product::getCategoryId).toList())
                .stream().collect(Collectors.toMap(Category::getId, Category::getFestivalId));
        boolean unavailable = false;
        for (var line : input.lines()) {
            var product = wanted.get(line.productId());
            if (product == null || festivalOfCategory.get(product.getCategoryId()) != bill.getFestivalId()) {
                throw new InvalidConfigException("Un prodotto dell'ordine non esiste nel menù.");
            }
            unavailable |= !product.isAvailable();
        }
        if (unavailable) {
            throw new ConfigConflictException("Alcuni prodotti sono esauriti. Aggiorna il menù.");
        }

        var now = Instant.now(clock);
        var order = orders.save(new CustomerOrder(billId, uuid, waiterId, now));
        var byDepartment = new EnumMap<Department, List<OrderInput.LineInput>>(Department.class);
        for (var line : input.lines()) {
            byDepartment.computeIfAbsent(wanted.get(line.productId()).getDepartment(), d -> new ArrayList<>())
                    .add(line);
        }
        byDepartment.forEach((department, departmentLines) -> {
            var ticket = tickets.save(new DepartmentTicket(order.getId(), department, now));
            for (var line : departmentLines) {
                var product = wanted.get(line.productId());
                lines.save(new OrderLine(ticket.getId(), product.getId(), product.getName(), product.getPriceCents(),
                        line.qty(), cleanNote(line.note())));
            }
        });
        if (bill.getStatus() == BillStatus.BILL_REQUESTED) {
            bill.setStatus(BillStatus.OPEN);
            bills.save(bill);
        }
        orders.flush();
        events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TABLES, null));
        byDepartment.keySet().forEach(d -> events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TICKETS, d)));
        return new Result(order, true);
    }

    /** The orders of a bill with their tickets and lines, oldest first. */
    @Transactional(readOnly = true)
    public List<BillView.OrderView> viewsOf(long billId) {
        return views(orders.findByBillIdOrderByIdAsc(billId));
    }

    @Transactional(readOnly = true)
    public List<BillView.OrderView> views(Collection<CustomerOrder> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        var found = tickets.findByOrderIdInOrderByIdAsc(list.stream().map(CustomerOrder::getId).toList());
        var allLines = lines.findByTicketIdInOrderByIdAsc(found.stream().map(DepartmentTicket::getId).toList());
        var voided = voids.voidedByLine(allLines.stream().map(OrderLine::getId).toList());
        var linesByTicket = allLines.stream().collect(Collectors.groupingBy(OrderLine::getTicketId));
        Map<Long, List<DepartmentTicket>> ticketsByOrder = found.stream()
                .collect(Collectors.groupingBy(DepartmentTicket::getOrderId));
        return list.stream().map(order -> new BillView.OrderView(order.getId(), order.getCreatedAt(),
                ticketsByOrder.getOrDefault(order.getId(), List.of()).stream()
                        .map(t -> new BillView.TicketView(t.getId(), t.getDepartment(), t.getStatus(),
                                linesByTicket.getOrDefault(t.getId(), List.of()).stream()
                                        .map(l -> new BillView.LineView(l.getId(), l.getNameSnapshot(),
                                                l.getPriceCentsSnapshot(), l.getQty(), l.getNote(),
                                                voided.getOrDefault(l.getId(), 0)))
                                        .toList()))
                        .toList())).toList();
    }

    private static String checkShape(OrderInput input) {
        if (input == null || input.clientUuid() == null) {
            throw new InvalidConfigException("Manca l'identificativo dell'invio.");
        }
        String uuid;
        try {
            uuid = UUID.fromString(input.clientUuid()).toString();
        } catch (IllegalArgumentException e) {
            throw new InvalidConfigException("L'identificativo dell'invio non è valido.");
        }
        if (input.lines() == null || input.lines().isEmpty() || input.lines().size() > MAX_LINES) {
            throw new InvalidConfigException("Un ordine ha da 1 a " + MAX_LINES + " righe.");
        }
        for (var line : input.lines()) {
            if (line == null || line.qty() < 1 || line.qty() > MAX_QTY) {
                throw new InvalidConfigException("La quantità va da 1 a " + MAX_QTY + ".");
            }
            if (line.note() != null && line.note().trim().length() > MAX_NOTE) {
                throw new InvalidConfigException("La nota è lunga al massimo " + MAX_NOTE + " caratteri.");
            }
        }
        return uuid;
    }

    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }
}
