package it.codewithfil.festpro.realtime;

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
import it.codewithfil.festpro.stations.Department;
import it.codewithfil.festpro.tables.TableService;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Acceptance criterion: a sent order shows up at the cashier within 2 seconds on the local network. Not
 * transactional on purpose: the event is delivered only after the commit, and the commit is part of the time.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderReachesCashierTest {

    /** An emitter that signals the first change it is sent. */
    static class Waiting extends SseEmitter {
        final CountDownLatch changed = new CountDownLatch(1);

        Waiting() {
            super(0L);
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            var text = new StringBuilder();
            builder.build().forEach(part -> text.append(part.getData()));
            if (text.toString().contains("\"kind\":\"TABLES\"")) {
                changed.countDown();
            }
        }
    }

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
    ChangeHub hub;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void submittedOrder_reachesTheCashierStreamWithinTwoSeconds() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Tempo", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var table = tables.create(festival, 1, tables.createArea(festival, "Sala").getId(), 6).getId();
            var category = menu.createCategory(festival, "Tutto").getId();
            var product = menu.createProduct(category, new ProductInput("Acqua", BigDecimal.valueOf(100),
                    Department.BAR, true, null)).getId();
            var waiter = users.create("tempo.cameriere", "482913", Role.WAITER, null).getId();
            var cashier = users.create("tempo.cassa", "password-tempo", Role.CASHIER, null);
            var bill = bills.open(waiter, table, 2).getId();
            var principal = new AppPrincipal(cashier.getId(), cashier.getUsername(), Role.CASHIER, null, true,
                    cashier.getSecretHash(), Instant.now());
            var fresh = (Waiting) hub.subscribe(principal, new Waiting());
            var input = new OrderInput(UUID.randomUUID().toString(), List.of(new OrderInput.LineInput(product, 1, null)));

            var started = Instant.now();
            orders.submit(waiter, bill, input);
            var arrived = fresh.changed.await(2, TimeUnit.SECONDS);
            var elapsed = Duration.between(started, Instant.now());

            assertThat(arrived).as("the cashier stream got the change").isTrue();
            assertThat(elapsed).isLessThan(Duration.ofSeconds(2));
        } finally {
            clean();
        }
    }

    private void clean() {
        hub.reset();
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
        jdbc.update("DELETE FROM user WHERE username IN ('tempo.cameriere', 'tempo.cassa')");
    }
}
