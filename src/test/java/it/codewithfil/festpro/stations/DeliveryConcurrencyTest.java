package it.codewithfil.festpro.stations;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.auth.AppPrincipal;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.auth.UserService;
import it.codewithfil.festpro.festival.FestivalInput;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.PaperFormat;
import it.codewithfil.festpro.menu.MenuService;
import it.codewithfil.festpro.menu.ProductInput;
import it.codewithfil.festpro.orders.BillService;
import it.codewithfil.festpro.orders.OrderInput;
import it.codewithfil.festpro.orders.OrderService;
import it.codewithfil.festpro.tables.TableService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Not transactional on purpose: deliveries and undos racing on one ticket row. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DeliveryConcurrencyTest {

    @Autowired
    FestivalService festivals;

    @Autowired
    TableService tables;

    @Autowired
    MenuService menu;

    @Autowired
    BillService bills;

    @Autowired
    OrderService orders;

    @Autowired
    StationService stations;

    @Autowired
    UserService users;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void deliverAndUndoRacing_neverFailAndEndConsistent() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Gara", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var table = tables.create(festival, 1, tables.createArea(festival, "Sala").getId(), 6).getId();
            var category = menu.createCategory(festival, "Tutto").getId();
            var product = menu.createProduct(category, new ProductInput("Gnocchi", BigDecimal.valueOf(850),
                    Department.KITCHEN, true, null)).getId();
            var waiter = users.create("gara.cameriere", "482913", Role.WAITER, null).getId();
            var bill = bills.open(waiter, table, 2).getId();
            orders.submit(waiter, bill, new OrderInput(UUID.randomUUID().toString(),
                    List.of(new OrderInput.LineInput(product, 1, null))));
            long ticket = jdbc.queryForObject("SELECT id FROM department_ticket", Long.class);
            var actor = new AppPrincipal(waiter, "gara.cameriere", Role.WAITER, null, true, "x", Instant.now());

            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(8)) {
                var results = java.util.stream.IntStream.range(0, 8).mapToObj(i -> pool.submit(() -> {
                    start.await();
                    if (i % 2 == 0) {
                        stations.deliver(actor, ticket);
                    } else {
                        stations.undo(actor, ticket);
                    }
                    return null;
                })).toList();
                start.countDown();
                for (var result : results) {
                    result.get();
                }
            }

            var status = jdbc.queryForObject("SELECT status FROM department_ticket WHERE id = ?", String.class, ticket);
            var deliveredAt = jdbc.queryForObject("SELECT delivered_at FROM department_ticket WHERE id = ?",
                    java.sql.Timestamp.class, ticket);
            assertThat(status).isIn("PENDING", "DELIVERED");
            assertThat(deliveredAt == null).isEqualTo(status.equals("PENDING"));
        } finally {
            clean();
        }
    }

    private void clean() {
        jdbc.update("DELETE FROM order_line");
        jdbc.update("DELETE FROM department_ticket");
        jdbc.update("DELETE FROM customer_order");
        jdbc.update("DELETE FROM bill");
        jdbc.update("DELETE FROM dining_table");
        jdbc.update("DELETE FROM area");
        jdbc.update("DELETE FROM product_allergen");
        jdbc.update("DELETE FROM product");
        jdbc.update("DELETE FROM category");
        jdbc.update("DELETE FROM festival");
        jdbc.update("DELETE FROM audit_log");
        jdbc.update("DELETE FROM user WHERE username = 'gara.cameriere'");
    }
}
