package it.codewithfil.festpro.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class WaiterPageTest extends AdminApiTest {

    @Test
    void mapPage_asWaiterCashierAdmin_ok() throws Exception {
        for (var session : new org.springframework.mock.web.MockHttpSession[] {waiter, cashier, admin}) {
            mvc.perform(get("/waiter").session(session)).andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("/js/waiter-tables.js")));
        }
        mvc.perform(get("/js/waiter-tables.js").session(waiter)).andExpect(status().isOk());
    }

    @Test
    void billPage_asWaiterCashierAdmin_ok() throws Exception {
        for (var session : new org.springframework.mock.web.MockHttpSession[] {waiter, cashier, admin}) {
            mvc.perform(get("/waiter/bills/7").session(session)).andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("/js/waiter-bill.js")))
                    .andExpect(content().string(Matchers.containsString("data-bill-id=\"7\"")));
        }
        mvc.perform(get("/js/waiter-bill.js").session(waiter)).andExpect(status().isOk());
    }

    @Test
    void pages_asStation_return403() throws Exception {
        mvc.perform(get("/waiter").session(station)).andExpect(status().isForbidden());
        mvc.perform(get("/waiter/bills/7").session(station)).andExpect(status().isForbidden());
    }

    @Test
    void pages_anonymous_redirectToLogin() throws Exception {
        mvc.perform(get("/waiter")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/waiter/bills/7")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void billPage_withNonNumericId_returns400or404() throws Exception {
        mvc.perform(get("/waiter/bills/abc").session(waiter)).andExpect(status().is4xxClientError());
    }

    @Test
    void home_showsTablesLinkToWaiterRolesOnly() throws Exception {
        for (var session : new org.springframework.mock.web.MockHttpSession[] {waiter, cashier, admin}) {
            mvc.perform(get("/").session(session))
                    .andExpect(content().string(Matchers.containsString("href=\"/waiter\"")));
        }
        mvc.perform(get("/").session(station))
                .andExpect(content().string(Matchers.not(Matchers.containsString("href=\"/waiter\""))));
    }
}
