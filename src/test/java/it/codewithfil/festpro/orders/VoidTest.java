package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.realtime.ChangeEvent;
import it.codewithfil.festpro.realtime.ChangeEvent.Kind;
import it.codewithfil.festpro.stations.Department;
import it.codewithfil.festpro.stations.StationFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class VoidTest extends StationFixture {

    @Autowired
    ApplicationEvents events;

    private long bill;
    private long line;

    /** 3 x Gnocchi (8,50) + 2 covers at 2,00. */
    @BeforeEach
    void order() throws Exception {
        bill = openBill(table1);
        sendLine(bill, gnocchi, 3);
        line = lineOf(gnocchi);
    }

    private org.springframework.test.web.servlet.ResultActions voidLine(long id, int qty, String reason,
            org.springframework.mock.web.MockHttpSession session) throws Exception {
        return call(POST, "/api/order-lines/" + id + "/void", session,
                "{\"qty\":%d,\"reason\":\"%s\"}".formatted(qty, reason));
    }

    @Test
    void void_partial_reducesTotalAndKeepsLine() throws Exception {
        voidLine(line, 1, "errore", cashier).andExpect(status().isNoContent());

        call(GET, "/api/bills/" + bill, cashier, null)
                .andExpect(jsonPath("$.totalCents").value(2 * 850 + 2 * 200))
                .andExpect(jsonPath("$.orders[0].tickets[0].lines[0].qty").value(3))
                .andExpect(jsonPath("$.orders[0].tickets[0].lines[0].voidedQty").value(1));
    }

    @Test
    void void_inTwoSteps_untilFullyVoided() throws Exception {
        voidLine(line, 1, "uno", cashier).andExpect(status().isNoContent());
        voidLine(line, 2, "due", admin).andExpect(status().isNoContent());

        call(GET, "/api/bills/" + bill, cashier, null).andExpect(jsonPath("$.totalCents").value(400))
                .andExpect(jsonPath("$.orders[0].tickets[0].lines[0].voidedQty").value(3))
                .andExpect(jsonPath("$.pendingTickets").value(0));
    }

    @Test
    void void_moreThanRemaining_isRefusedAndSavesNothing() throws Exception {
        voidLine(line, 2, "uno", cashier).andExpect(status().isNoContent());

        voidLine(line, 2, "troppi", cashier).andExpect(status().isBadRequest());
        voidLine(line, 0, "zero", cashier).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT SUM(qty) FROM line_void", Integer.class)).isEqualTo(2);
    }

    @Test
    void void_blankOrLongReason_returns400() throws Exception {
        voidLine(line, 1, "   ", cashier).andExpect(status().isBadRequest());
        voidLine(line, 1, "x".repeat(201), cashier).andExpect(status().isBadRequest());
        call(POST, "/api/order-lines/" + line + "/void", cashier, "{\"qty\":1}").andExpect(status().isBadRequest());
    }

    @Test
    void void_onClosedBill_returns409() throws Exception {
        jdbc.update("UPDATE bill SET status = 'PAID' WHERE id = ?", bill);
        entities.clear();

        voidLine(line, 1, "tardi", cashier).andExpect(status().isConflict());
    }

    @Test
    void void_wouldExceedDiscount_returns409() throws Exception {
        jdbc.update("UPDATE bill SET discount_cents = 2900 WHERE id = ?", bill);
        entities.clear();

        voidLine(line, 1, "sconto", cashier).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM line_void", Integer.class)).isZero();
    }

    @Test
    void coversReduction_wouldExceedDiscount_returns409() throws Exception {
        jdbc.update("UPDATE bill SET discount_cents = 2900 WHERE id = ?", bill);
        entities.clear();

        call(org.springframework.http.HttpMethod.PUT, "/api/bills/" + bill + "/covers", cashier, "{\"covers\":1}")
                .andExpect(status().isConflict());
    }

    @Test
    void void_publishesTablesAndTicketsEvents() throws Exception {
        events.clear();

        voidLine(line, 1, "errore", cashier);

        assertThat(events.stream(ChangeEvent.class).toList()).containsExactlyInAnyOrder(
                new ChangeEvent(Kind.TABLES, null), new ChangeEvent(Kind.TICKETS, Department.KITCHEN));
    }

    @Test
    void void_writesAudit() throws Exception {
        voidLine(line, 1, "errore", cashier);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE action = 'LINE_VOIDED'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void void_unknownLine_returns404() throws Exception {
        voidLine(999999, 1, "no", cashier).andExpect(status().isNotFound());
    }

    @Test
    void void_waiterStationAnonymous_areRefused() throws Exception {
        voidLine(line, 1, "no", waiter).andExpect(status().isForbidden());
        voidLine(line, 1, "no", station).andExpect(status().isForbidden());
        voidLine(line, 1, "no", null).andExpect(status().isUnauthorized());
    }

    @Test
    void pendingTickets_ignoresFullyVoided() throws Exception {
        call(GET, "/api/bills/" + bill, cashier, null).andExpect(jsonPath("$.pendingTickets").value(1));

        voidLine(line, 3, "tutto", cashier);

        call(GET, "/api/bills/" + bill, cashier, null).andExpect(jsonPath("$.pendingTickets").value(0));
    }
}
