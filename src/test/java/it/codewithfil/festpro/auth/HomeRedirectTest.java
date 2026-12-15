package it.codewithfil.festpro.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.Test;

class HomeRedirectTest extends AdminApiTest {

    @Test
    void home_waiter_goesToTables() throws Exception {
        mvc.perform(get("/").session(waiter)).andExpect(redirectedUrl("/waiter"));
    }

    @Test
    void home_cashier_goesToCashDesk() throws Exception {
        mvc.perform(get("/").session(cashier)).andExpect(redirectedUrl("/cashier"));
    }

    @Test
    void home_station_goesToItsOwnScreen() throws Exception {
        mvc.perform(get("/").session(station)).andExpect(redirectedUrl("/station/kitchen"));
        mvc.perform(get("/").session(barStation)).andExpect(redirectedUrl("/station/bar"));
    }

    @Test
    void home_admin_staysOnTheMenu() throws Exception {
        mvc.perform(get("/").session(admin)).andExpect(status().isOk());
    }
}
