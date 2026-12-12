package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CounterSaleTest extends StationFixture {

    private String body(String uuid, long... products) {
        var lines = new StringBuilder();
        for (int i = 0; i < products.length; i++) {
            lines.append(i > 0 ? "," : "").append("{\"productId\":").append(products[i]).append(",\"qty\":")
                    .append(i == 0 ? 2 : 1).append('}');
        }
        return "{\"clientUuid\":\"%s\",\"lines\":[%s]}".formatted(uuid, lines);
    }

    private org.springframework.test.web.servlet.ResultActions sell(String uuid,
            org.springframework.mock.web.MockHttpSession session, long... products) throws Exception {
        return call(POST, "/api/counter-sales", session, body(uuid, products));
    }

    @Test
    void sale_createsPaidBillWithoutTable_numberOne() throws Exception {
        sell(UUID.randomUUID().toString(), cashier, gnocchi, acqua).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.tableId").doesNotExist())
                .andExpect(jsonPath("$.counterNumber").value(1))
                .andExpect(jsonPath("$.covers").value(0))
                .andExpect(jsonPath("$.totalCents").value(2 * 850 + 100))
                .andExpect(jsonPath("$.pendingTickets").value(2));

        assertThat(jdbc.queryForObject("SELECT closed_at FROM bill WHERE counter_number = 1",
                java.sql.Timestamp.class)).isNotNull();
    }

    @Test
    void sale_nextNumbersIncrease() throws Exception {
        sell(UUID.randomUUID().toString(), cashier, gnocchi);
        sell(UUID.randomUUID().toString(), admin, acqua).andExpect(jsonPath("$.counterNumber").value(2));
    }

    @Test
    void sale_numberRestartsNextBusinessDay() throws Exception {
        sell(UUID.randomUUID().toString(), cashier, gnocchi);
        jdbc.update("UPDATE bill SET business_day = DATE_SUB(business_day, INTERVAL 1 DAY)");
        entities.clear();

        sell(UUID.randomUUID().toString(), cashier, gnocchi).andExpect(jsonPath("$.counterNumber").value(1));
    }

    @Test
    void sale_repeatedUuid_returnsSameSaleWith200() throws Exception {
        var uuid = UUID.randomUUID().toString();
        sell(uuid, cashier, gnocchi).andExpect(status().isCreated());

        sell(uuid, cashier, gnocchi).andExpect(status().isOk()).andExpect(jsonPath("$.counterNumber").value(1));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bill", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_order", Integer.class)).isEqualTo(1);
    }

    @Test
    void sale_ticketsAppearInQueueAsCounter() throws Exception {
        sell(UUID.randomUUID().toString(), cashier, gnocchi);

        call(GET, "/api/stations/KITCHEN/tickets", station, null)
                .andExpect(jsonPath("$.tickets.length()").value(1))
                .andExpect(jsonPath("$.tickets[0].tableNumber").doesNotExist())
                .andExpect(jsonPath("$.tickets[0].counterNumber").value(1));
    }

    @Test
    void sale_appearsInArchive() throws Exception {
        sell(UUID.randomUUID().toString(), cashier, gnocchi);

        call(GET, "/api/archive/bills", cashier, null).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].counterNumber").value(1)).andExpect(jsonPath("$[0].status").value("PAID"));
    }

    @Test
    void sale_soldOutProduct_returns409AndSavesNothing() throws Exception {
        call(PATCH, "/api/products/" + gnocchi + "/availability", cashier, "{\"available\":false}");

        sell(UUID.randomUUID().toString(), cashier, gnocchi).andExpect(status().isConflict());
        sell(UUID.randomUUID().toString(), cashier, acqua, gnocchi).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_order", Integer.class)).isZero();
    }

    @Test
    void sale_invalidOrder_returns400() throws Exception {
        call(POST, "/api/counter-sales", cashier, "{\"clientUuid\":\"" + UUID.randomUUID() + "\",\"lines\":[]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void sale_noActiveFestival_returns409() throws Exception {
        jdbc.update("UPDATE festival SET active = FALSE");
        entities.clear();

        sell(UUID.randomUUID().toString(), cashier, gnocchi).andExpect(status().isConflict());
    }

    @Test
    void sale_waiterStationAnonymous_areRefused() throws Exception {
        sell(UUID.randomUUID().toString(), waiter, gnocchi).andExpect(status().isForbidden());
        sell(UUID.randomUUID().toString(), station, gnocchi).andExpect(status().isForbidden());
        sell(UUID.randomUUID().toString(), null, gnocchi).andExpect(status().isUnauthorized());
    }
}
