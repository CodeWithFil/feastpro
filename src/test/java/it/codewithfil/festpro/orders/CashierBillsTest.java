package it.codewithfil.festpro.orders;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import org.junit.jupiter.api.Test;

class CashierBillsTest extends StationFixture {

    @Test
    void list_showsOpenBillsWithTotals_requestedFirst() throws Exception {
        long first = openBill(table1);
        sendLine(first, gnocchi, 1);
        long second = openBill(table2);
        call(POST, "/api/bills/" + second + "/request", waiter, null);

        call(GET, "/api/cashier/bills", cashier, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[0].status").value("BILL_REQUESTED"))
                .andExpect(jsonPath("$[0].tableNumber").value(2))
                .andExpect(jsonPath("$[1].id").value(first))
                .andExpect(jsonPath("$[1].totalCents").value(850 + 400))
                .andExpect(jsonPath("$[1].pendingTickets").value(1))
                .andExpect(jsonPath("$[1].lastOrderAt").exists());
    }

    @Test
    void list_leavesOutClosedBills() throws Exception {
        long bill = openBill(table1);
        call(POST, "/api/bills/" + bill + "/close", cashier, null);

        call(GET, "/api/cashier/bills", cashier, null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void list_cashierAndAdminOnly() throws Exception {
        call(GET, "/api/cashier/bills", admin, null).andExpect(status().isOk());
        call(GET, "/api/cashier/bills", waiter, null).andExpect(status().isForbidden());
        call(GET, "/api/cashier/bills", station, null).andExpect(status().isForbidden());
        call(GET, "/api/cashier/bills", null, null).andExpect(status().isUnauthorized());
    }
}
