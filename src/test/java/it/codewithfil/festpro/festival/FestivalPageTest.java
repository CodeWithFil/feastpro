package it.codewithfil.festpro.festival;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.junit.jupiter.api.Test;

class FestivalPageTest extends AdminApiTest {

    @Test
    void page_asAdmin_ok() throws Exception {
        mvc.perform(get("/admin/festival").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/js/festival.js")));
        mvc.perform(get("/js/festival.js").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/").session(admin))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/festival")));
    }

    @Test
    void page_asCashier_returns403() throws Exception {
        mvc.perform(get("/admin/festival").session(cashier)).andExpect(status().isForbidden());
    }

    @Test
    void page_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/admin/festival")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}
