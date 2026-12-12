package it.codewithfil.festpro.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class WaiterPendingPageTest extends AdminApiTest {

    @Test
    void pendingPage_waiterCashierAdmin_ok() throws Exception {
        for (var session : new org.springframework.mock.web.MockHttpSession[] {waiter, cashier, admin}) {
            mvc.perform(get("/waiter/pending").session(session)).andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("/js/waiter-pending.js")))
                    .andExpect(content().string(Matchers.containsString("/js/stream.js")));
        }
        mvc.perform(get("/js/waiter-pending.js").session(waiter)).andExpect(status().isOk());
    }

    @Test
    void pendingPage_station_returns403() throws Exception {
        mvc.perform(get("/waiter/pending").session(station)).andExpect(status().isForbidden());
    }

    @Test
    void pendingPage_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/waiter/pending")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void mapAndBillPages_listenToTheStreamAndLinkToPending() throws Exception {
        mvc.perform(get("/waiter").session(waiter))
                .andExpect(content().string(Matchers.containsString("/js/stream.js")))
                .andExpect(content().string(Matchers.containsString("href=\"/waiter/pending\"")));
        mvc.perform(get("/waiter/bills/7").session(waiter))
                .andExpect(content().string(Matchers.containsString("/js/stream.js")));
    }
}
