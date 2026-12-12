package it.codewithfil.festpro.stations;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class StationPageTest extends AdminApiTest {

    @Test
    void page_ownDepartmentAndAdmin_ok() throws Exception {
        mvc.perform(get("/station/kitchen").session(station)).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("data-department=\"KITCHEN\"")))
                .andExpect(content().string(Matchers.containsString("/js/station.js")))
                .andExpect(content().string(Matchers.containsString("/js/stream.js")));
        mvc.perform(get("/station/bar").session(barStation)).andExpect(status().isOk());
        mvc.perform(get("/station/kitchen").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/station/bar").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/js/station.js").session(station)).andExpect(status().isOk());
        mvc.perform(get("/js/stream.js").session(waiter)).andExpect(status().isOk());
    }

    @Test
    void page_otherDepartmentStation_returns403() throws Exception {
        mvc.perform(get("/station/bar").session(station)).andExpect(status().isForbidden());
        mvc.perform(get("/station/kitchen").session(barStation)).andExpect(status().isForbidden());
    }

    @Test
    void page_waiterAndCashier_returns403() throws Exception {
        mvc.perform(get("/station/kitchen").session(waiter)).andExpect(status().isForbidden());
        mvc.perform(get("/station/kitchen").session(cashier)).andExpect(status().isForbidden());
    }

    @Test
    void page_unknownDepartment_returns404() throws Exception {
        mvc.perform(get("/station/pizzeria").session(admin)).andExpect(status().isNotFound());
    }

    @Test
    void page_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/station/kitchen")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void home_showsStationLinks() throws Exception {
        mvc.perform(get("/").session(station))
                .andExpect(content().string(Matchers.containsString("href=\"/station/kitchen\"")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("href=\"/station/bar\""))));
        mvc.perform(get("/").session(admin))
                .andExpect(content().string(Matchers.containsString("href=\"/station/kitchen\"")))
                .andExpect(content().string(Matchers.containsString("href=\"/station/bar\"")));
        mvc.perform(get("/").session(waiter))
                .andExpect(content().string(Matchers.not(Matchers.containsString("/station/"))));
    }
}
