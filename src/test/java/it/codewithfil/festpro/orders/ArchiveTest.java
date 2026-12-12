package it.codewithfil.festpro.orders;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.stations.StationFixture;
import org.junit.jupiter.api.Test;

class ArchiveTest extends StationFixture {

    @Test
    void archive_listsPaidAndCancelledOfToday_newestFirst() throws Exception {
        long paid = openBill(table1);
        sendLine(paid, gnocchi, 2);
        call(POST, "/api/bills/" + paid + "/close", cashier, null);
        long cancelled = openBill(table2);
        call(POST, "/api/bills/" + cancelled + "/cancel", waiter, null);
        openBill(table1);

        call(GET, "/api/archive/bills", cashier, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(cancelled))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"))
                .andExpect(jsonPath("$[0].tableNumber").value(2))
                .andExpect(jsonPath("$[1].id").value(paid))
                .andExpect(jsonPath("$[1].status").value("PAID"))
                .andExpect(jsonPath("$[1].totalCents").value(2 * 850 + 2 * 200))
                .andExpect(jsonPath("$[1].closedAt").exists());
    }

    @Test
    void archive_otherDay_isEmpty() throws Exception {
        long bill = openBill(table1);
        call(POST, "/api/bills/" + bill + "/close", cashier, null);

        call(GET, "/api/archive/bills?day=2000-01-01", cashier, null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void archive_cashierAndAdminOnly() throws Exception {
        call(GET, "/api/archive/bills", admin, null).andExpect(status().isOk());
        call(GET, "/api/archive/bills", waiter, null).andExpect(status().isForbidden());
        call(GET, "/api/archive/bills", station, null).andExpect(status().isForbidden());
        call(GET, "/api/archive/bills", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void archive_badDay_returns400() throws Exception {
        call(GET, "/api/archive/bills?day=ieri", cashier, null).andExpect(status().isBadRequest());
    }
}
