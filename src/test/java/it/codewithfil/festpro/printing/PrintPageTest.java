package it.codewithfil.festpro.printing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class PrintPageTest extends AdminApiTest {

    @Test
    void billScript_opensThePdfEndpoint() throws Exception {
        mvc.perform(get("/js/cashier-bill.js").session(cashier)).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("/pdf")))
                .andExpect(content().string(Matchers.containsString("Conto PDF")));
    }

    @Test
    void festivalScript_opensThePreviewEndpoint() throws Exception {
        mvc.perform(get("/js/festival.js").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("/paper-preview")))
                .andExpect(content().string(Matchers.containsString("Anteprima")));
    }

    @Test
    void festivalPage_staysAdminOnly() throws Exception {
        mvc.perform(get("/admin/festival").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/admin/festival").session(cashier)).andExpect(status().isForbidden());
    }
}
