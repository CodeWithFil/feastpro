package it.codewithfil.festpro.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import it.codewithfil.festpro.AdminApiTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class NavigationTest extends AdminApiTest {

    private void assertNav(String url, MockHttpSession session, String nav) throws Exception {
        mvc.perform(get(url).session(session))
                .andExpect(content().string(Matchers.containsString("data-nav=\"" + nav + "\"")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Indietro"))));
    }

    @Test
    void waiterPages_carryTheBottomBar() throws Exception {
        for (var url : new String[] {"/waiter", "/waiter/pending", "/waiter/bills/7"}) {
            assertNav(url, waiter, "waiter");
        }
    }

    @Test
    void cashierPages_carryTheCashierBar() throws Exception {
        for (var url : new String[] {"/cashier", "/cashier/bills/7", "/cashier/counter", "/cashier/archive",
                "/cashier/summary", "/cashier/availability"}) {
            assertNav(url, cashier, "cashier");
        }
    }

    @Test
    void adminPages_carryTheAdminBar() throws Exception {
        for (var url : new String[] {"/admin/festival", "/admin/tables", "/admin/menu", "/admin/users",
                "/admin/report"}) {
            assertNav(url, admin, "admin");
        }
    }

    @Test
    void waiterBar_offersTheCashDeskOnlyToCashierAndAdmin() throws Exception {
        mvc.perform(get("/waiter").session(waiter))
                .andExpect(content().string(Matchers.not(Matchers.containsString("href=\"/cashier\""))));
        mvc.perform(get("/waiter").session(cashier))
                .andExpect(content().string(Matchers.containsString("href=\"/cashier\"")));
    }

    @Test
    void billPage_keepsRareActionsInTheMoreMenu() throws Exception {
        mvc.perform(get("/waiter/bills/7").session(waiter))
                .andExpect(content().string(Matchers.containsString("<details id=\"more\"")))
                .andExpect(content().string(Matchers.containsString("id=\"categories\"")));
    }
}
