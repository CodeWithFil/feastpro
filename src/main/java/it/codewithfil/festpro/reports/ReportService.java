package it.codewithfil.festpro.reports;

import it.codewithfil.festpro.festival.BusinessDay;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.reports.ReportModel.DayReport;
import it.codewithfil.festpro.reports.ReportModel.FestivalReport;
import it.codewithfil.festpro.reports.ReportModel.ProductRow;
import it.codewithfil.festpro.reports.ReportModel.TakingsRow;
import it.codewithfil.festpro.reports.ReportModel.VoidRow;
import it.codewithfil.festpro.stations.Department;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only reports over paid bills. Quantities belong to the business day of the order, takings to the day the
 * bill was closed, voids to the day of the void. Days are cut with {@link BusinessDay}, in Java, so the result does
 * not depend on the time zone of the database.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final String LINE_REMAINING =
            "(l.qty - COALESCE((SELECT SUM(v.qty) FROM line_void v WHERE v.order_line_id = l.id), 0))";

    private final JdbcClient jdbc;
    private final BusinessDay days;
    private final FestivalService festivals;

    ReportService(JdbcClient jdbc, BusinessDay days, FestivalService festivals) {
        this.jdbc = jdbc;
        this.days = days;
        this.festivals = festivals;
    }

    private record Line(Instant orderedAt, Department department, long productId, String name, int remaining,
            int price) {
    }

    private record PaidBill(Instant closedAt, int linesCents, int coversCents, int discountCents) {
    }

    private record Void(Instant at, Department department, String product, int qty, int price, String reason) {
    }

    public DayReport day(long festivalId, LocalDate day) {
        var lines = lines(festivalId).stream().filter(l -> days.of(l.orderedAt()).equals(day)).toList();
        var bills = paidBills(festivalId).stream().filter(b -> days.of(b.closedAt()).equals(day)).toList();
        var voids = voids(festivalId).stream().filter(v -> days.of(v.at()).equals(day)).toList();
        return new DayReport(day, products(lines, true).stream().toList(), takings(day, bills), voidRows(voids));
    }

    public FestivalReport festival(long festivalId) {
        var festival = festivals.find(festivalId);
        var lines = lines(festivalId);
        var bills = paidBills(festivalId);
        var perDay = new TreeMap<LocalDate, List<PaidBill>>();
        bills.forEach(b -> perDay.computeIfAbsent(days.of(b.closedAt()), d -> new ArrayList<>()).add(b));
        var byDay = perDay.entrySet().stream().map(e -> takings(e.getKey(), e.getValue())).toList();
        return new FestivalReport(festivalId, festival.getName(), products(lines, true),
                products(lines, false), departments(lines), byDay, takings(null, bills), voidRows(voids(festivalId)));
    }

    /** Rows per product, and per day too when {@code perDay} is true; sorted by day, department, name. */
    private List<ProductRow> products(List<Line> lines, boolean perDay) {
        record Key(LocalDate day, Department department, long productId, String name) {
        }
        var sums = new LinkedHashMap<Key, int[]>();
        for (var line : lines) {
            if (line.remaining() <= 0) {
                continue;
            }
            var key = new Key(perDay ? days.of(line.orderedAt()) : null, line.department(), line.productId(),
                    line.name());
            var sum = sums.computeIfAbsent(key, k -> new int[2]);
            sum[0] += line.remaining();
            sum[1] += line.remaining() * line.price();
        }
        return sums.entrySet().stream()
                .map(e -> new ProductRow(e.getKey().day(), e.getKey().department(), e.getKey().productId(),
                        e.getKey().name(), e.getValue()[0], e.getValue()[1]))
                .sorted(Comparator.comparing(ProductRow::day, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(ProductRow::department).thenComparing(ProductRow::name))
                .toList();
    }

    private List<ProductRow> departments(List<Line> lines) {
        var sums = new TreeMap<Department, int[]>();
        for (var line : lines) {
            if (line.remaining() > 0) {
                var sum = sums.computeIfAbsent(line.department(), k -> new int[2]);
                sum[0] += line.remaining();
                sum[1] += line.remaining() * line.price();
            }
        }
        return sums.entrySet().stream()
                .map(e -> new ProductRow(null, e.getKey(), 0, e.getKey().name(), e.getValue()[0], e.getValue()[1]))
                .toList();
    }

    private static TakingsRow takings(LocalDate day, List<PaidBill> bills) {
        int lines = bills.stream().mapToInt(PaidBill::linesCents).sum();
        int covers = bills.stream().mapToInt(PaidBill::coversCents).sum();
        int discount = bills.stream().mapToInt(PaidBill::discountCents).sum();
        return new TakingsRow(day, bills.size(), lines, covers, discount, lines + covers - discount);
    }

    private List<VoidRow> voidRows(List<Void> voids) {
        return voids.stream().sorted(Comparator.comparing(Void::at))
                .map(v -> new VoidRow(days.of(v.at()), v.department(), v.product(), v.qty(), v.qty() * v.price(),
                        v.reason(), v.at()))
                .toList();
    }

    private List<Line> lines(long festivalId) {
        return jdbc.sql("""
                SELECT o.created_at AS at, t.department AS department, p.id AS product_id, p.name AS name,
                       %s AS remaining, l.price_cents_snapshot AS price
                FROM order_line l
                JOIN department_ticket t ON l.ticket_id = t.id
                JOIN customer_order o ON t.order_id = o.id
                JOIN bill b ON o.bill_id = b.id
                JOIN product p ON l.product_id = p.id
                WHERE b.festival_id = ? AND b.status = 'PAID'""".formatted(LINE_REMAINING))
                .param(festivalId)
                .query((rs, n) -> new Line(instant(rs, "at"), Department.valueOf(rs.getString("department")),
                        rs.getLong("product_id"), rs.getString("name"), rs.getInt("remaining"), rs.getInt("price")))
                .list();
    }

    private List<PaidBill> paidBills(long festivalId) {
        return jdbc.sql("""
                SELECT b.closed_at AS closed_at, b.covers * b.cover_cents_snapshot AS covers_cents,
                       b.discount_cents AS discount_cents,
                       COALESCE((SELECT SUM(%s * l.price_cents_snapshot)
                                 FROM order_line l
                                 JOIN department_ticket t ON l.ticket_id = t.id
                                 JOIN customer_order o ON t.order_id = o.id
                                 WHERE o.bill_id = b.id), 0) AS lines_cents
                FROM bill b
                WHERE b.festival_id = ? AND b.status = 'PAID'""".formatted(LINE_REMAINING))
                .param(festivalId)
                .query((rs, n) -> new PaidBill(instant(rs, "closed_at"), rs.getInt("lines_cents"),
                        rs.getInt("covers_cents"), rs.getInt("discount_cents")))
                .list();
    }

    private List<Void> voids(long festivalId) {
        return jdbc.sql("""
                SELECT v.voided_at AS at, v.qty AS qty, v.reason AS reason, l.price_cents_snapshot AS price,
                       p.name AS name, t.department AS department
                FROM line_void v
                JOIN order_line l ON v.order_line_id = l.id
                JOIN department_ticket t ON l.ticket_id = t.id
                JOIN customer_order o ON t.order_id = o.id
                JOIN bill b ON o.bill_id = b.id
                JOIN product p ON l.product_id = p.id
                WHERE b.festival_id = ?""")
                .param(festivalId)
                .query((rs, n) -> new Void(instant(rs, "at"), Department.valueOf(rs.getString("department")),
                        rs.getString("name"), rs.getInt("qty"), rs.getInt("price"), rs.getString("reason")))
                .list();
    }

    /** Timestamps are stored in UTC. */
    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
