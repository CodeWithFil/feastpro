package it.codewithfil.festpro.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class ReportPageTest extends ReportFixture {

    @Test
    void dayCsv_isAnAttachmentWithTheDayTotals() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 2);
        orderedAt(bill, DAY1 + "T20:00:00");
        closeAt(bill, DAY1 + "T21:00:00");

        var result = call(GET, "/api/reports/day/csv?day=" + DAY1, cashier, null).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", Matchers.containsString("attachment")))
                .andExpect(header().string("Content-Disposition", Matchers.containsString("riepilogo-" + DAY1)))
                .andReturn().getResponse().getContentAsByteArray();

        var text = new String(result, StandardCharsets.UTF_8);
        assertThat(text).startsWith("\uFEFF").contains("Cucina;Gnocchi;2;17,00").contains("1;17,00;4,00;0,00;21,00");
    }

    @Test
    void festivalCsv_adminOnly() throws Exception {
        var url = "/api/reports/festival/" + festivalId() + "/csv";
        call(GET, url, admin, null).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", Matchers.containsString("attachment")));
        call(GET, url, cashier, null).andExpect(status().isForbidden());
        call(GET, url, waiter, null).andExpect(status().isForbidden());
        call(GET, url, station, null).andExpect(status().isForbidden());
        call(GET, url, null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void dayCsv_refusesWaiterStationAndAnonymous() throws Exception {
        call(GET, "/api/reports/day/csv", waiter, null).andExpect(status().isForbidden());
        call(GET, "/api/reports/day/csv", station, null).andExpect(status().isForbidden());
        call(GET, "/api/reports/day/csv", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void summaryPage_cashierAndAdmin_ok_others_refused() throws Exception {
        for (var session : new org.springframework.mock.web.MockHttpSession[] {cashier, admin}) {
            mvc.perform(get("/cashier/summary").session(session)).andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("/js/summary.js")));
        }
        mvc.perform(get("/cashier/summary").session(waiter)).andExpect(status().isForbidden());
        mvc.perform(get("/cashier/summary").session(station)).andExpect(status().isForbidden());
        mvc.perform(get("/cashier/summary")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void reportPage_adminOnly() throws Exception {
        mvc.perform(get("/admin/report").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("/js/report.js")));
        mvc.perform(get("/admin/report").session(cashier)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/report").session(waiter)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/report")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void scriptsAreServed() throws Exception {
        for (var script : new String[] {"/js/summary.js", "/js/report.js", "/js/report-tables.js"}) {
            mvc.perform(get(script).session(admin)).andExpect(status().isOk());
        }
    }

    @Test
    void links_appearForTheRightRoles() throws Exception {
        mvc.perform(get("/").session(admin)).andExpect(content().string(Matchers.containsString("href=\"/admin/report\"")));
        mvc.perform(get("/cashier").session(cashier))
                .andExpect(content().string(Matchers.containsString("href=\"/cashier/summary\"")));
        mvc.perform(get("/cashier").session(cashier))
                .andExpect(content().string(Matchers.not(Matchers.containsString("href=\"/admin/report\""))));
    }
}
