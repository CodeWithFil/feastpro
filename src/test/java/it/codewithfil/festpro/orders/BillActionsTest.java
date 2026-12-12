package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.AdminApiTest;
import it.codewithfil.festpro.festival.FestivalRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class BillActionsTest extends AdminApiTest {

    @Autowired
    FestivalRepository festivals;

    @Autowired
    BillRepository bills;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entities;

    private long festival;
    private long table1;
    private long table2;
    private long table3;
    private long bill;

    @BeforeEach
    void setUpBill() throws Exception {
        festivals.deleteAll();
        festivals.flush();
        festival = newFestival("Sagra");
        long area = newArea(festival, "Sala");
        table1 = newTable(festival, area, 1, 6);
        table2 = newTable(festival, area, 2, 4);
        table3 = newTable(festival, area, 3, 4);
        bill = idOf(call(POST, "/api/tables/" + table1 + "/bill", waiter, "{\"covers\":2}"));
    }

    private ResultActions covers(Object unused, org.springframework.mock.web.MockHttpSession who, int covers) throws Exception {
        return call(PUT, "/api/bills/" + bill + "/covers", who, "{\"covers\":" + covers + "}");
    }

    private void setStatus(String status) {
        jdbc.update("UPDATE bill SET status = ? WHERE id = ?", status, bill);
        entities.clear();
    }

    @Test
    void covers_waiterIncrease_ok() throws Exception {
        covers(null, waiter, 4).andExpect(status().isOk()).andExpect(jsonPath("$.covers").value(4));
        covers(null, waiter, 4).andExpect(status().isOk());
    }

    @Test
    void covers_waiterReduce_returns409() throws Exception {
        covers(null, waiter, 5);

        covers(null, waiter, 3).andExpect(status().isConflict());
        assertThat(bills.findById(bill).orElseThrow().getCovers()).isEqualTo(5);
    }

    @Test
    void covers_cashierReduce_ok() throws Exception {
        covers(null, waiter, 5);

        covers(null, cashier, 1).andExpect(status().isOk()).andExpect(jsonPath("$.covers").value(1));
    }

    @Test
    void covers_zeroNegativeOrOverSeats_returns400() throws Exception {
        covers(null, cashier, 0).andExpect(status().isBadRequest());
        covers(null, cashier, -2).andExpect(status().isBadRequest());
        covers(null, waiter, 7).andExpect(status().isBadRequest());
    }

    @Test
    void request_setsStateAndIsRepeatable() throws Exception {
        call(POST, "/api/bills/" + bill + "/request", waiter, null).andExpect(status().isNoContent());
        call(POST, "/api/bills/" + bill + "/request", waiter, null).andExpect(status().isNoContent());

        call(GET, "/api/tables", waiter, null).andExpect(jsonPath("$[0].state").value("BILL_REQUESTED"));
    }

    @Test
    void closedBill_rejectsEveryChange() throws Exception {
        setStatus("PAID");

        covers(null, waiter, 4).andExpect(status().isConflict());
        call(POST, "/api/bills/" + bill + "/request", waiter, null).andExpect(status().isConflict());
        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":" + table2 + "}")
                .andExpect(status().isConflict());
        call(POST, "/api/bills/" + bill + "/cancel", waiter, null).andExpect(status().isConflict());
    }

    @Test
    void move_toFreeTable_ok() throws Exception {
        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":" + table2 + "}")
                .andExpect(status().isNoContent());

        call(GET, "/api/tables", waiter, null)
                .andExpect(jsonPath("$[0].state").value("FREE"))
                .andExpect(jsonPath("$[1].state").value("OPEN")).andExpect(jsonPath("$[1].billId").value(bill));
        call(GET, "/api/bills/" + bill, waiter, null).andExpect(jsonPath("$.tableNumber").value(2));
    }

    @Test
    void move_toBusySameOrForeignTable_rejected() throws Exception {
        call(POST, "/api/tables/" + table2 + "/bill", waiter, "{\"covers\":1}");
        long other = newFestival("Altra");
        long foreign = newTable(other, newArea(other, "Sala"), 1, 4);

        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":" + table2 + "}")
                .andExpect(status().isConflict());
        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":" + table1 + "}")
                .andExpect(status().isConflict());
        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":" + foreign + "}")
                .andExpect(status().isNotFound());
        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":999999}").andExpect(status().isNotFound());
    }

    @Test
    void cancel_withoutOrders_freesTable() throws Exception {
        call(POST, "/api/bills/" + bill + "/cancel", waiter, null).andExpect(status().isNoContent());

        call(GET, "/api/tables", waiter, null).andExpect(jsonPath("$[0].state").value("FREE"));
        call(POST, "/api/tables/" + table1 + "/bill", waiter, "{\"covers\":3}").andExpect(status().isCreated());
    }

    @Test
    void read_showsTotalOfCovers() throws Exception {
        covers(null, waiter, 4);

        call(GET, "/api/bills/" + bill, waiter, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.covers").value(4))
                .andExpect(jsonPath("$.coverCents").value(200))
                .andExpect(jsonPath("$.totalCents").value(800))
                .andExpect(jsonPath("$.orders.length()").value(0));
    }

    @Test
    void read_closedBill_waiter404_cashierAndAdmin200() throws Exception {
        setStatus("PAID");

        call(GET, "/api/bills/" + bill, waiter, null).andExpect(status().isNotFound());
        call(GET, "/api/bills/" + bill, cashier, null).andExpect(status().isOk());
        call(GET, "/api/bills/" + bill, admin, null).andExpect(status().isOk());
        call(GET, "/api/bills/999999", waiter, null).andExpect(status().isNotFound());
    }

    @Test
    void endpoints_asStationAnonymous_rejected() throws Exception {
        String base = "/api/bills/" + bill;
        String body = "{\"covers\":3,\"tableId\":" + table3 + "}";
        for (Object[] endpoint : new Object[][] {
                {GET, base}, {PUT, base + "/covers"}, {POST, base + "/request"},
                {POST, base + "/move"}, {POST, base + "/cancel"}}) {
            var method = (HttpMethod) endpoint[0];
            var url = (String) endpoint[1];
            call(method, url, station, body).andExpect(status().isForbidden());
            call(method, url, null, body).andExpect(status().isUnauthorized());
        }
        assertThat(bills.findById(bill).orElseThrow().getStatus()).isEqualTo(BillStatus.OPEN);
        assertThat(bills.findById(bill).orElseThrow().getCovers()).isEqualTo(2);
    }
}
