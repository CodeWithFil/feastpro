package it.codewithfil.festpro.reports;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.festival.BusinessDay;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReportDayTest extends ReportFixture {

    @Autowired
    BusinessDay days;

    private org.springframework.test.web.servlet.ResultActions day(String date) throws Exception {
        return call(GET, "/api/reports/day?day=" + date, cashier, null);
    }

    @Test
    void day_quantitiesFromPaidBillsOnly_netOfVoids() throws Exception {
        long paid = openBill(table1);
        sendLine(paid, gnocchi, 3);
        sendLine(paid, acqua, 2);
        call(POST, "/api/order-lines/" + lineOf(gnocchi) + "/void", cashier, "{\"qty\":1,\"reason\":\"errore\"}");
        orderedAt(paid, DAY1 + "T20:00:00");
        closeAt(paid, DAY1 + "T21:00:00");
        long open = openBill(table2);
        sendLine(open, acqua, 5);
        orderedAt(open, DAY1 + "T20:30:00");

        day(DAY1).andExpect(status().isOk())
                .andExpect(jsonPath("$.products.length()").value(2))
                .andExpect(jsonPath("$.products[?(@.name=='Gnocchi')].qty").value(2))
                .andExpect(jsonPath("$.products[?(@.name=='Gnocchi')].cents").value(1700))
                .andExpect(jsonPath("$.products[?(@.name=='Gnocchi')].department").value("KITCHEN"))
                .andExpect(jsonPath("$.products[?(@.name=='Acqua')].qty").value(2))
                .andExpect(jsonPath("$.products[?(@.name=='Acqua')].cents").value(200));
    }

    @Test
    void day_cancelledBillIsNotCounted_butItsVoidIsListed() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 1);
        call(POST, "/api/order-lines/" + lineOf(gnocchi) + "/void", cashier, "{\"qty\":1,\"reason\":\"provato\"}");
        call(POST, "/api/bills/" + bill + "/cancel", cashier, null).andExpect(status().isNoContent());
        orderedAt(bill, DAY1 + "T20:00:00");
        voidedAt(DAY1 + "T20:05:00");
        jdbc.update("UPDATE bill SET closed_at = ?", local(DAY1 + "T20:10:00"));

        day(DAY1).andExpect(jsonPath("$.products.length()").value(0))
                .andExpect(jsonPath("$.takings.bills").value(0))
                .andExpect(jsonPath("$.voids.length()").value(1));
    }

    @Test
    void day_takingsSplitLinesCoversDiscount_totalIsLinesPlusCoversMinusDiscount() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 2);
        call(PUT, "/api/bills/" + bill + "/discount", admin, "{\"discountCents\":300}");
        orderedAt(bill, DAY1 + "T20:00:00");
        closeAt(bill, DAY1 + "T21:00:00");

        day(DAY1).andExpect(jsonPath("$.takings.bills").value(1))
                .andExpect(jsonPath("$.takings.linesCents").value(1700))
                .andExpect(jsonPath("$.takings.coversCents").value(400))
                .andExpect(jsonPath("$.takings.discountCents").value(300))
                .andExpect(jsonPath("$.takings.totalCents").value(1800));
    }

    @Test
    void day_orderAt0330_belongsToPreviousDay_at0410_toTheDay() throws Exception {
        long early = openBill(table1);
        sendLine(early, gnocchi, 1);
        orderedAt(early, DAY2 + "T03:30:00");
        closeAt(early, DAY2 + "T05:00:00");
        long later = openBill(table2);
        sendLine(later, acqua, 4);
        orderedAt(later, DAY2 + "T04:10:00");
        closeAt(later, DAY2 + "T05:00:00");

        day(DAY1).andExpect(jsonPath("$.products.length()").value(1))
                .andExpect(jsonPath("$.products[0].name").value("Gnocchi"));
        day(DAY2).andExpect(jsonPath("$.products.length()").value(1))
                .andExpect(jsonPath("$.products[0].name").value("Acqua"))
                .andExpect(jsonPath("$.products[0].qty").value(4))
                .andExpect(jsonPath("$.takings.bills").value(2));
    }

    @Test
    void day_quantityFollowsOrderDay_takingsFollowClosingDay() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 1);
        orderedAt(bill, DAY1 + "T23:00:00");
        closeAt(bill, DAY2 + "T10:00:00");

        day(DAY1).andExpect(jsonPath("$.products.length()").value(1)).andExpect(jsonPath("$.takings.bills").value(0));
        day(DAY2).andExpect(jsonPath("$.products.length()").value(0)).andExpect(jsonPath("$.takings.bills").value(1))
                .andExpect(jsonPath("$.takings.totalCents").value(850 + 400));
    }

    @Test
    void day_counterSalesAreIncluded() throws Exception {
        call(POST, "/api/counter-sales", cashier, "{\"clientUuid\":\"" + UUID.randomUUID()
                + "\",\"lines\":[{\"productId\":" + acqua + ",\"qty\":3}]}").andExpect(status().isCreated());
        jdbc.update("UPDATE customer_order SET created_at = ?", local(DAY1 + "T19:00:00"));
        jdbc.update("UPDATE bill SET closed_at = ?", local(DAY1 + "T19:00:00"));
        entities.clear();

        day(DAY1).andExpect(jsonPath("$.products[0].qty").value(3)).andExpect(jsonPath("$.takings.bills").value(1))
                .andExpect(jsonPath("$.takings.totalCents").value(300));
    }

    @Test
    void day_voidsListedOnVoidDay_withReasonAndValue() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 2);
        call(POST, "/api/order-lines/" + lineOf(gnocchi) + "/void", cashier, "{\"qty\":1,\"reason\":\"freddo\"}");
        orderedAt(bill, DAY1 + "T20:00:00");
        voidedAt(DAY2 + "T10:00:00");

        day(DAY2).andExpect(jsonPath("$.voids.length()").value(1)).andExpect(jsonPath("$.voids[0].reason").value("freddo"))
                .andExpect(jsonPath("$.voids[0].qty").value(1)).andExpect(jsonPath("$.voids[0].cents").value(850))
                .andExpect(jsonPath("$.voids[0].department").value("KITCHEN"))
                .andExpect(jsonPath("$.voids[0].product").value("Gnocchi"));
        day(DAY1).andExpect(jsonPath("$.voids.length()").value(0));
    }

    @Test
    void day_discountEqualToAllLines_totalIsNotNegative() throws Exception {
        long bill = openBill(table1);
        sendLine(bill, gnocchi, 1);
        call(PUT, "/api/bills/" + bill + "/discount", admin, "{\"discountCents\":1250}").andExpect(status().isNoContent());
        orderedAt(bill, DAY1 + "T20:00:00");
        closeAt(bill, DAY1 + "T21:00:00");

        day(DAY1).andExpect(jsonPath("$.takings.totalCents").value(0));
    }

    @Test
    void day_defaultsToToday() throws Exception {
        call(GET, "/api/reports/day", cashier, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.day").value(days.of(Instant.now()).toString()));
    }

    @Test
    void day_malformedDate_returns400() throws Exception {
        day("ieri").andExpect(status().isBadRequest());
    }

    @Test
    void day_emptyDay_returnsEmptyTables() throws Exception {
        day("2000-01-01").andExpect(status().isOk()).andExpect(jsonPath("$.products.length()").value(0))
                .andExpect(jsonPath("$.takings.bills").value(0)).andExpect(jsonPath("$.takings.totalCents").value(0))
                .andExpect(jsonPath("$.voids.length()").value(0));
    }

    @Test
    void day_cashierAndAdmin_ok_waiterStationAnonymous_refused() throws Exception {
        call(GET, "/api/reports/day", admin, null).andExpect(status().isOk());
        call(GET, "/api/reports/day", waiter, null).andExpect(status().isForbidden());
        call(GET, "/api/reports/day", station, null).andExpect(status().isForbidden());
        call(GET, "/api/reports/day", null, null).andExpect(status().isUnauthorized());
    }
}
