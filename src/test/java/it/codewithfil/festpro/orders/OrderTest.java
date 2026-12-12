package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import it.codewithfil.festpro.festival.FestivalRepository;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class OrderTest extends AdminApiTest {

    @Autowired
    FestivalRepository festivals;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entities;

    private long festival;
    private long table1;
    private long table2;
    private long bill;
    private long gnocchi;
    private long acqua;
    private long esaurito;

    private long product(long category, String name, int price, String department, boolean available)
            throws Exception {
        return idOf(asAdmin(POST, "/api/admin/categories/" + category + "/products",
                "{\"name\":\"%s\",\"priceCents\":%d,\"department\":\"%s\",\"available\":%b}"
                        .formatted(name, price, department, available)));
    }

    @BeforeEach
    void setUpOrder() throws Exception {
        festivals.deleteAll();
        festivals.flush();
        festival = newFestival("Sagra");
        long area = newArea(festival, "Sala");
        table1 = newTable(festival, area, 1, 6);
        table2 = newTable(festival, area, 2, 4);
        long cat = idOf(asAdmin(POST, "/api/admin/festivals/" + festival + "/categories", "{\"name\":\"Tutto\"}"));
        gnocchi = product(cat, "Gnocchi", 850, "KITCHEN", true);
        acqua = product(cat, "Acqua", 100, "BAR", true);
        esaurito = product(cat, "Finito", 500, "KITCHEN", false);
        bill = idOf(call(POST, "/api/tables/" + table1 + "/bill", waiter, "{\"covers\":2}"));
    }

    private static String line(long product, int qty, String note) {
        return "{\"productId\":%d,\"qty\":%d%s}".formatted(product, qty, note == null ? "" : ",\"note\":\"" + note + "\"");
    }

    private static String order(String uuid, String... lines) {
        return "{\"clientUuid\":\"%s\",\"lines\":[%s]}".formatted(uuid, String.join(",", lines));
    }

    private ResultActions send(long billId, String body) throws Exception {
        return call(POST, "/api/bills/" + billId + "/orders", waiter, body);
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }

    @Test
    void submit_mixedOrder_createsOneTicketPerDepartment() throws Exception {
        send(bill, order(UUID.randomUUID().toString(), line(gnocchi, 2, "senza sale"), line(acqua, 1, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tickets.length()").value(2))
                .andExpect(jsonPath("$.tickets[0].department").value("KITCHEN"))
                .andExpect(jsonPath("$.tickets[0].lines[0].name").value("Gnocchi"))
                .andExpect(jsonPath("$.tickets[0].lines[0].qty").value(2))
                .andExpect(jsonPath("$.tickets[0].lines[0].note").value("senza sale"))
                .andExpect(jsonPath("$.tickets[1].department").value("BAR"))
                .andExpect(jsonPath("$.tickets[1].lines[0].name").value("Acqua"));

        assertThat(count("department_ticket")).isEqualTo(2);
        call(GET, "/api/bills/" + bill, waiter, null)
                .andExpect(jsonPath("$.orders.length()").value(1))
                .andExpect(jsonPath("$.totalCents").value(2 * 850 + 100 + 2 * 200));
    }

    @Test
    void submit_singleDepartment_createsOneTicket() throws Exception {
        send(bill, order(UUID.randomUUID().toString(), line(acqua, 3, null)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.tickets.length()").value(1));
    }

    @Test
    void submit_snapshotsNameAndPrice_priceChangeDoesNotAlterBill() throws Exception {
        send(bill, order(UUID.randomUUID().toString(), line(gnocchi, 1, null)));

        asAdmin(PUT, "/api/admin/products/" + gnocchi,
                "{\"name\":\"Gnocchi nuovi\",\"priceCents\":1200,\"department\":\"KITCHEN\",\"available\":true}")
                .andExpect(status().isOk());

        call(GET, "/api/bills/" + bill, waiter, null)
                .andExpect(jsonPath("$.orders[0].tickets[0].lines[0].name").value("Gnocchi"))
                .andExpect(jsonPath("$.orders[0].tickets[0].lines[0].priceCents").value(850))
                .andExpect(jsonPath("$.totalCents").value(850 + 2 * 200));
    }

    @Test
    void submit_sameUuidTwice_returnsSameOrderWith200() throws Exception {
        var uuid = UUID.randomUUID().toString();
        long first = idOf(send(bill, order(uuid, line(gnocchi, 1, null))).andExpect(status().isCreated()));

        long second = idOf(send(bill, order(uuid, line(gnocchi, 1, null))).andExpect(status().isOk()));

        assertThat(second).isEqualTo(first);
        assertThat(count("customer_order")).isEqualTo(1);
        assertThat(count("order_line")).isEqualTo(1);
    }

    @Test
    void submit_sameUuidOtherBill_returns409() throws Exception {
        var uuid = UUID.randomUUID().toString();
        send(bill, order(uuid, line(gnocchi, 1, null)));
        long other = idOf(call(POST, "/api/tables/" + table2 + "/bill", waiter, "{\"covers\":1}"));

        send(other, order(uuid, line(gnocchi, 1, null))).andExpect(status().isConflict());
        assertThat(count("customer_order")).isEqualTo(1);
    }

    @Test
    void submit_unavailableOrForeignOrUnknownProduct_createsNothing() throws Exception {
        long other = newFestival("Altra");
        long otherCat = idOf(asAdmin(POST, "/api/admin/festivals/" + other + "/categories", "{\"name\":\"X\"}"));
        long foreign = product(otherCat, "Altrui", 100, "BAR", true);

        send(bill, order(UUID.randomUUID().toString(), line(gnocchi, 1, null), line(esaurito, 1, null)))
                .andExpect(status().isConflict());
        send(bill, order(UUID.randomUUID().toString(), line(gnocchi, 1, null), line(foreign, 1, null)))
                .andExpect(status().isBadRequest());
        send(bill, order(UUID.randomUUID().toString(), line(999999, 1, null))).andExpect(status().isBadRequest());

        assertThat(count("customer_order")).isZero();
        assertThat(count("department_ticket")).isZero();
        assertThat(count("order_line")).isZero();
    }

    @Test
    void submit_closedOrCancelledBill_returns409() throws Exception {
        jdbc.update("UPDATE bill SET status = 'PAID' WHERE id = ?", bill);
        entities.clear();
        send(bill, order(UUID.randomUUID().toString(), line(gnocchi, 1, null))).andExpect(status().isConflict());

        jdbc.update("UPDATE bill SET status = 'CANCELLED' WHERE id = ?", bill);
        entities.clear();
        send(bill, order(UUID.randomUUID().toString(), line(gnocchi, 1, null))).andExpect(status().isConflict());
        send(999999, order(UUID.randomUUID().toString(), line(gnocchi, 1, null))).andExpect(status().isNotFound());
        assertThat(count("customer_order")).isZero();
    }

    @Test
    void submit_afterBillRequest_reopensBill() throws Exception {
        call(POST, "/api/bills/" + bill + "/request", waiter, null).andExpect(status().isNoContent());

        send(bill, order(UUID.randomUUID().toString(), line(acqua, 1, null))).andExpect(status().isCreated());

        call(GET, "/api/bills/" + bill, waiter, null).andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void submit_invalidLines_returns400() throws Exception {
        var uuid = UUID.randomUUID().toString();
        send(bill, order(uuid)).andExpect(status().isBadRequest());
        send(bill, order(uuid, line(gnocchi, 0, null))).andExpect(status().isBadRequest());
        send(bill, order(uuid, line(gnocchi, -1, null))).andExpect(status().isBadRequest());
        send(bill, order(uuid, line(gnocchi, 100, null))).andExpect(status().isBadRequest());
        send(bill, order(uuid, line(gnocchi, 1, "x".repeat(201)))).andExpect(status().isBadRequest());
        send(bill, order("non-un-uuid", line(gnocchi, 1, null))).andExpect(status().isBadRequest());
        send(bill, "{\"lines\":[" + line(gnocchi, 1, null) + "]}").andExpect(status().isBadRequest());
        var many = new String[101];
        java.util.Arrays.fill(many, line(acqua, 1, null));
        send(bill, order(uuid, many)).andExpect(status().isBadRequest());
        assertThat(count("customer_order")).isZero();

        var hundred = new String[100];
        java.util.Arrays.fill(hundred, line(acqua, 1, null));
        send(bill, order(uuid, hundred)).andExpect(status().isCreated());
        send(bill, order(UUID.randomUUID().toString(), line(acqua, 99, "x".repeat(200))))
                .andExpect(status().isCreated());
    }

    @Test
    void cancel_withOrders_returns409() throws Exception {
        send(bill, order(UUID.randomUUID().toString(), line(acqua, 1, null)));

        call(POST, "/api/bills/" + bill + "/cancel", waiter, null).andExpect(status().isConflict());
        call(GET, "/api/tables", waiter, null).andExpect(jsonPath("$[0].state").value("OPEN"));
    }

    @Test
    void endpoints_asStationAnonymous_rejected_cashierAllowed() throws Exception {
        var body = order(UUID.randomUUID().toString(), line(acqua, 1, null));
        call(POST, "/api/bills/" + bill + "/orders", station, body).andExpect(status().isForbidden());
        call(POST, "/api/bills/" + bill + "/orders", null, body).andExpect(status().isUnauthorized());
        assertThat(count("customer_order")).isZero();

        call(POST, "/api/bills/" + bill + "/orders", cashier, body).andExpect(status().isCreated());
    }
}
