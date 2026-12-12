package it.codewithfil.festpro.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class CashierPageTest extends AdminApiTest {

    private static final String[][] PAGES = {
        {"/cashier", "/js/cashier-dashboard.js"},
        {"/cashier/bills/7", "/js/cashier-bill.js"},
        {"/cashier/counter", "/js/cashier-counter.js"},
        {"/cashier/archive", "/js/cashier-archive.js"},
        {"/cashier/availability", "/js/cashier-availability.js"}
    };

    @Test
    void pages_cashierAndAdmin_ok() throws Exception {
        for (var page : PAGES) {
            for (var session : new org.springframework.mock.web.MockHttpSession[] {cashier, admin}) {
                mvc.perform(get(page[0]).session(session)).andExpect(status().isOk())
                        .andExpect(content().string(Matchers.containsString(page[1])));
            }
            mvc.perform(get(page[1]).session(cashier)).andExpect(status().isOk());
        }
    }

    @Test
    void billPage_carriesBillIdAndAdminFlag() throws Exception {
        mvc.perform(get("/cashier/bills/7").session(cashier))
                .andExpect(content().string(Matchers.containsString("data-bill-id=\"7\"")))
                .andExpect(content().string(Matchers.containsString("data-admin=\"false\"")));
        mvc.perform(get("/cashier/bills/7").session(admin))
                .andExpect(content().string(Matchers.containsString("data-admin=\"true\"")));
    }

    @Test
    void pages_waiterAndStation_return403() throws Exception {
        for (var page : PAGES) {
            mvc.perform(get(page[0]).session(waiter)).andExpect(status().isForbidden());
            mvc.perform(get(page[0]).session(station)).andExpect(status().isForbidden());
        }
    }

    @Test
    void pages_anonymous_redirectToLogin() throws Exception {
        for (var page : PAGES) {
            mvc.perform(get(page[0])).andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void home_showsCashierLinkToCashierAndAdminOnly() throws Exception {
        mvc.perform(get("/").session(cashier)).andExpect(content().string(Matchers.containsString("href=\"/cashier\"")));
        mvc.perform(get("/").session(admin)).andExpect(content().string(Matchers.containsString("href=\"/cashier\"")));
        mvc.perform(get("/").session(waiter))
                .andExpect(content().string(Matchers.not(Matchers.containsString("href=\"/cashier\""))));
    }
}
