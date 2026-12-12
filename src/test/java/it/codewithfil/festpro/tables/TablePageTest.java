package it.codewithfil.festpro.tables;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.Test;

class TablePageTest extends AdminApiTest {

    @Test
    void page_asAdmin_ok() throws Exception {
        mvc.perform(get("/admin/tables").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/js/tables.js")));
        mvc.perform(get("/js/tables.js").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/").session(admin))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/tables")));
    }

    @Test
    void page_asCashier_returns403() throws Exception {
        mvc.perform(get("/admin/tables").session(cashier)).andExpect(status().isForbidden());
    }

    @Test
    void page_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/admin/tables")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}
