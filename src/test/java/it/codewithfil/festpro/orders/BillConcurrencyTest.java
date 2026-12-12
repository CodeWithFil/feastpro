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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Not transactional on purpose: the unique key of the database is what is being tested. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BillConcurrencyTest {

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
    void open_concurrentlySameTable_createsOneBill() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Gara", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var area = tables.createArea(festival, "Sala").getId();
            var table = tables.create(festival, 1, area, 6).getId();
            var waiter = users.create("gara.cameriere", "482913", Role.WAITER, null).getId();
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(6)) {
                var results = java.util.stream.IntStream.range(0, 6).mapToObj(i -> pool.submit(() -> {
                    start.await();
                    try {
                        bills.open(waiter, table, 2);
                        return true;
                    } catch (RuntimeException lost) {
                        return false;
                    }
                })).toList();
                start.countDown();
                long winners = 0;
                for (var result : results) {
                    winners += result.get() ? 1 : 0;
                }

                assertThat(winners).isEqualTo(1);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bill", Integer.class)).isEqualTo(1);
            }
        } finally {
            clean();
        }
    }

    @Test
    void move_concurrentlyToSameFreeTable_onlyOneWins() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Gara", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var area = tables.createArea(festival, "Sala").getId();
            var waiter = users.create("gara.cameriere", "482913", Role.WAITER, null).getId();
            var target = tables.create(festival, 9, area, 6).getId();
            var billIds = new java.util.ArrayList<Long>();
            for (int number = 1; number <= 4; number++) {
                var table = tables.create(festival, number, area, 6).getId();
                billIds.add(bills.open(waiter, table, 2).getId());
            }
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(4)) {
                var results = billIds.stream().map(id -> pool.submit(() -> {
                    start.await();
                    try {
                        bills.move(id, target);
                        return true;
                    } catch (RuntimeException lost) {
                        return false;
                    }
                })).toList();
                start.countDown();
                long winners = 0;
                for (var result : results) {
                    winners += result.get() ? 1 : 0;
                }

                assertThat(winners).isEqualTo(1);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bill WHERE table_id = ?", Integer.class, target))
                        .isEqualTo(1);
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
        jdbc.update("DELETE FROM festival");
        jdbc.update("DELETE FROM audit_log");
        jdbc.update("DELETE FROM user WHERE username = 'gara.cameriere'");
    }
}
