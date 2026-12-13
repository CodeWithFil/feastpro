package it.codewithfil.festpro.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

class ReportFestivalTest extends ReportFixture {

    private String report() throws Exception {
        return call(GET, "/api/reports/festival/" + festivalId(), admin, null).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
    }

    private int totalOf(long bill) throws Exception {
        var body = call(GET, "/api/bills/" + bill, cashier, null).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.totalCents")).intValue();
    }

    @Test
    void festival_totalsEqualSumOfPaidBillViews() throws Exception {
        long first = openBill(table1);
        sendLine(first, gnocchi, 3);
        sendLine(first, acqua, 2);
        call(PUT, "/api/bills/" + first + "/discount", admin, "{\"discountCents\":250}");
        orderedAt(first, DAY1 + "T20:00:00");
        closeAt(first, DAY1 + "T21:00:00");
        long second = openBill(table2);
        sendLine(second, acqua, 4);
        orderedAt(second, DAY2 + "T20:00:00");
        closeAt(second, DAY2 + "T21:00:00");

        var body = report();

        int expected = totalOf(first) + totalOf(second);
        assertThat(((Number) JsonPath.read(body, "$.takings.totalCents")).intValue()).isEqualTo(expected);
        assertThat(((Number) JsonPath.read(body, "$.takings.bills")).intValue()).isEqualTo(2);
        int lines = ((Number) JsonPath.read(body, "$.takings.linesCents")).intValue();
        int covers = ((Number) JsonPath.read(body, "$.takings.coversCents")).intValue();
        int discount = ((Number) JsonPath.read(body, "$.takings.discountCents")).intValue();
        assertThat(lines + covers - discount).isEqualTo(expected);
    }

    @Test
    void festival_groupsByProductDepartmentAndDay() throws Exception {
        long first = openBill(table1);
        sendLine(first, gnocchi, 3);
        sendLine(first, acqua, 2);
        orderedAt(first, DAY1 + "T20:00:00");
        closeAt(first, DAY1 + "T21:00:00");
        long second = openBill(table2);
        sendLine(second, acqua, 4);
        orderedAt(second, DAY2 + "T20:00:00");
        closeAt(second, DAY2 + "T21:00:00");

        call(GET, "/api/reports/festival/" + festivalId(), admin, null)
                .andExpect(jsonPath("$.products.length()").value(3))
                .andExpect(jsonPath("$.productTotals.length()").value(2))
                .andExpect(jsonPath("$.productTotals[?(@.name=='Acqua')].qty").value(6))
                .andExpect(jsonPath("$.departmentTotals[?(@.name=='BAR')].qty").value(6))
                .andExpect(jsonPath("$.departmentTotals[?(@.name=='KITCHEN')].qty").value(3))
                .andExpect(jsonPath("$.takingsByDay.length()").value(2))
                .andExpect(jsonPath("$.takingsByDay[0].day").value(DAY1))
                .andExpect(jsonPath("$.takingsByDay[1].day").value(DAY2));
    }

    @Test
    void festival_noPaidBills_isEmptyNotError() throws Exception {
        long open = openBill(table1);
        sendLine(open, gnocchi, 1);

        call(GET, "/api/reports/festival/" + festivalId(), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.products.length()").value(0)).andExpect(jsonPath("$.takings.bills").value(0))
                .andExpect(jsonPath("$.takings.totalCents").value(0));
    }

    @Test
    void festival_unknown_returns404() throws Exception {
        call(GET, "/api/reports/festival/999999", admin, null).andExpect(status().isNotFound());
    }

    @Test
    void festival_adminOnly_cashierWaiterStationAnonymous_refused() throws Exception {
        var url = "/api/reports/festival/" + festivalId();
        call(GET, url, cashier, null).andExpect(status().isForbidden());
        call(GET, url, waiter, null).andExpect(status().isForbidden());
        call(GET, url, station, null).andExpect(status().isForbidden());
        call(GET, url, null, null).andExpect(status().isUnauthorized());
    }
}
