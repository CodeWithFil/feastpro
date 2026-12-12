package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import org.junit.jupiter.api.Test;

class CloseBillTest extends StationFixture {

    @Test
    void close_fromOpen_ok_tableFreeAgain() throws Exception {
        long bill = openBill(table1);

        call(POST, "/api/bills/" + bill + "/close", cashier, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID")).andExpect(jsonPath("$.pendingTickets").value(0));

        call(GET, "/api/tables", waiter, null).andExpect(jsonPath("$[0].state").value("FREE"));
        openBill(table1);
        assertThat(jdbc.queryForObject("SELECT closed_by FROM bill WHERE id = ?", Long.class, bill)).isNotNull();
    }

    @Test
    void close_fromBillRequested_ok() throws Exception {
        long bill = openBill(table1);
        call(POST, "/api/bills/" + bill + "/request", waiter, null);

        call(POST, "/api/bills/" + bill + "/close", admin, null).andExpect(status().isOk());
    }

    @Test
    void close_twice_returns409() throws Exception {
        long bill = openBill(table1);
        call(POST, "/api/bills/" + bill + "/close", cashier, null).andExpect(status().isOk());

        call(POST, "/api/bills/" + bill + "/close", cashier, null).andExpect(status().isConflict());
    }

    @Test
    void close_reportsTicketsNotYetDelivered() throws Exception {
        long bill = openBill(table1);
        send(bill, null, gnocchi, acqua);

        call(POST, "/api/bills/" + bill + "/close", cashier, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingTickets").value(2));

        call(GET, "/api/stations/KITCHEN/tickets", station, null).andExpect(jsonPath("$.tickets.length()").value(1));
    }

    @Test
    void close_writesAudit() throws Exception {
        long bill = openBill(table1);
        call(POST, "/api/bills/" + bill + "/close", cashier, null);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE action = 'BILL_CLOSED'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void close_waiterStationAnonymous_areRefused() throws Exception {
        long bill = openBill(table1);
        call(POST, "/api/bills/" + bill + "/close", waiter, null).andExpect(status().isForbidden());
        call(POST, "/api/bills/" + bill + "/close", station, null).andExpect(status().isForbidden());
        call(POST, "/api/bills/" + bill + "/close", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void close_unknownBill_returns404() throws Exception {
        call(POST, "/api/bills/999999/close", cashier, null).andExpect(status().isNotFound());
    }
}
