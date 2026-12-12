package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.auth.UserService;
import it.codewithfil.festpro.festival.FestivalInput;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.PaperFormat;
import it.codewithfil.festpro.menu.MenuService;
import it.codewithfil.festpro.menu.ProductInput;
import it.codewithfil.festpro.stations.Department;
import it.codewithfil.festpro.tables.TableService;
import java.math.BigDecimal;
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

/** Not transactional on purpose: the lock and the unique key of the database are what is being tested. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderConcurrencyTest {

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
    void submit_concurrentSameUuid_createsOneOrder() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Gara", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var table = tables.create(festival, 1, tables.createArea(festival, "Sala").getId(), 6).getId();
            var category = menu.createCategory(festival, "Tutto").getId();
            var product = menu.createProduct(category, new ProductInput("Acqua", BigDecimal.valueOf(100),
                    Department.BAR, true, null)).getId();
            var waiter = users.create("gara.cameriere", "482913", Role.WAITER, null).getId();
            var bill = bills.open(waiter, table, 2).getId();
            var input = new OrderInput(UUID.randomUUID().toString(), List.of(new OrderInput.LineInput(product, 1, null)));
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(6)) {
                var results = java.util.stream.IntStream.range(0, 6).mapToObj(i -> pool.submit(() -> {
                    start.await();
                    return orders.submit(waiter, bill, input).order().getId();
                })).toList();
                start.countDown();
                var ids = new java.util.HashSet<Long>();
                for (var result : results) {
                    ids.add(result.get());
                }

                assertThat(ids).hasSize(1);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_order", Integer.class)).isEqualTo(1);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_line", Integer.class)).isEqualTo(1);
            }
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
