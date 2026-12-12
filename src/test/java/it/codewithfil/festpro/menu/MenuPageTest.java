package it.codewithfil.festpro.menu;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.Test;

class MenuPageTest extends AdminApiTest {

    @Test
    void page_asAdmin_ok() throws Exception {
        mvc.perform(get("/admin/menu").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/js/menu.js")));
        mvc.perform(get("/js/menu.js").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/").session(admin))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/menu")));
    }

    @Test
    void page_asCashier_returns403() throws Exception {
        mvc.perform(get("/admin/menu").session(cashier)).andExpect(status().isForbidden());
    }

    @Test
    void page_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/admin/menu")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}
