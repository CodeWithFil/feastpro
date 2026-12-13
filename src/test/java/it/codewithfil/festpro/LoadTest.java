package it.codewithfil.festpro;

import static org.assertj.core.api.Assertions.assertThat;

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
import it.codewithfil.festpro.stations.Department;
import it.codewithfil.festpro.tables.TableService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Acceptance criterion: 20 waiters and 60 tables without errors. Not transactional on purpose: the locks and unique
 * keys of the database are what is being loaded. Each waiter opens 3 tables and sends 2 mixed orders on each, and
 * repeats one send with the same client uuid.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LoadTest {

    private static final int WAITERS = 20;
    private static final int TABLES_EACH = 3;
    private static final int ORDERS_PER_TABLE = 2;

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
    UserService users;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void twentyWaiters_sixtyTables_noErrors() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Carico", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 200, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var area = tables.createArea(festival, "Sala").getId();
            var category = menu.createCategory(festival, "Tutto").getId();
            var food = menu.createProduct(category, new ProductInput("Gnocchi", BigDecimal.valueOf(850),
                    Department.KITCHEN, true, null)).getId();
            var drink = menu.createProduct(category, new ProductInput("Acqua", BigDecimal.valueOf(100),
                    Department.BAR, true, null)).getId();
            var tableIds = new ArrayList<Long>();
            for (int number = 1; number <= WAITERS * TABLES_EACH; number++) {
                tableIds.add(tables.create(festival, number, area, 6).getId());
            }
            var waiterIds = new ArrayList<Long>();
            for (int i = 0; i < WAITERS; i++) {
                waiterIds.add(users.create("carico.cameriere" + i, "482913", Role.WAITER, null).getId());
            }

            var start = new CountDownLatch(1);
            var failures = new ArrayList<Throwable>();
            try (var pool = Executors.newFixedThreadPool(WAITERS)) {
                List<Future<?>> results = new ArrayList<>();
                for (int w = 0; w < WAITERS; w++) {
                    int waiterIndex = w;
                    results.add(pool.submit(() -> {
                        start.await();
                        for (int t = 0; t < TABLES_EACH; t++) {
                            var table = tableIds.get(waiterIndex * TABLES_EACH + t);
                            var bill = bills.open(waiterIds.get(waiterIndex), table, 4).getId();
                            for (int o = 0; o < ORDERS_PER_TABLE; o++) {
                                var input = new OrderInput(UUID.randomUUID().toString(), List.of(
                                        new OrderInput.LineInput(food, 2, null),
                                        new OrderInput.LineInput(drink, 3, "ghiaccio")));
                                orders.submit(waiterIds.get(waiterIndex), bill, input);
                                if (o == 0) {
                                    orders.submit(waiterIds.get(waiterIndex), bill, input);
                                }
                            }
                        }
                        return null;
                    }));
                }
                start.countDown();
                for (var result : results) {
                    try {
                        result.get();
                    } catch (Exception e) {
                        failures.add(e);
                    }
                }
            }

            assertThat(failures).isEmpty();
            assertThat(count("SELECT COUNT(*) FROM bill")).isEqualTo(WAITERS * TABLES_EACH);
            assertThat(count("SELECT COUNT(*) FROM customer_order")).isEqualTo(WAITERS * TABLES_EACH * ORDERS_PER_TABLE);
            assertThat(count("SELECT COUNT(DISTINCT client_uuid) FROM customer_order"))
                    .isEqualTo(WAITERS * TABLES_EACH * ORDERS_PER_TABLE);
            assertThat(count("SELECT COUNT(*) FROM (SELECT table_id FROM bill WHERE status IN ('OPEN','BILL_REQUESTED') "
                    + "GROUP BY table_id HAVING COUNT(*) > 1) d")).isZero();
            assertThat(count("SELECT COUNT(*) FROM department_ticket")).isEqualTo(WAITERS * TABLES_EACH * ORDERS_PER_TABLE * 2);
            assertThat(count("SELECT COUNT(*) FROM (SELECT order_id FROM department_ticket GROUP BY order_id "
                    + "HAVING COUNT(*) <> 2 OR COUNT(DISTINCT department) <> 2) d")).isZero();
            assertThat(count("SELECT COUNT(*) FROM order_line")).isEqualTo(WAITERS * TABLES_EACH * ORDERS_PER_TABLE * 2);
        } finally {
            clean();
        }
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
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
        jdbc.update("DELETE FROM user WHERE username LIKE 'carico.cameriere%'");
    }
}
