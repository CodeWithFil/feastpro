package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.auth.UserService;
import it.codewithfil.festpro.festival.FestivalInput;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.PaperFormat;
import it.codewithfil.festpro.tables.TableService;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Not transactional on purpose: two reopens, and a reopen against a new bill, race on the table. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ReopenConcurrencyTest {

    @Autowired
    FestivalService festivals;

    @Autowired
    TableService tables;

    @Autowired
    BillService bills;

    @Autowired
    UserService users;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void reopen_concurrently_endsWithOneOpenBill() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Gara", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var table = tables.create(festival, 1, tables.createArea(festival, "Sala").getId(), 6).getId();
            var admin = users.create("gara.admin", "password-gara", Role.ADMIN, null).getId();
            var first = bills.open(admin, table, 2).getId();
            bills.close(admin, first);
            var second = bills.open(admin, table, 2).getId();
            bills.close(admin, second);

            var wins = new AtomicInteger();
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(4)) {
                var results = java.util.stream.Stream.of(first, second, first, second).map(id -> pool.submit(() -> {
                    start.await();
                    try {
                        bills.reopen(admin, id);
                        wins.incrementAndGet();
                    } catch (RuntimeException expected) {
                        // The table is taken or the bill is already open again.
                    }
                    return null;
                })).toList();
                start.countDown();
                for (var result : results) {
                    result.get();
                }
            }

            assertThat(wins.get()).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bill WHERE status = 'OPEN'", Integer.class))
                    .isEqualTo(1);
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
        jdbc.update("DELETE FROM user WHERE username = 'gara.admin'");
    }
}
