package it.codewithfil.festpro.stations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.realtime.ChangeEvent;
import it.codewithfil.festpro.realtime.ChangeEvent.Kind;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class DeliveryTest extends StationFixture {

    @Autowired
    ApplicationEvents events;

    private long pendingTicket() throws Exception {
        send(openBill(table1), null, gnocchi);
        events.clear();
        return lastTicket("KITCHEN");
    }

    private long ticketEvents() {
        return events.stream(ChangeEvent.class).filter(e -> e.kind() == Kind.TICKETS).count();
    }

    @Test
    void deliver_removesFromQueueButNotFromBill() throws Exception {
        long ticket = pendingTicket();
        long bill = jdbc.queryForObject("SELECT bill_id FROM customer_order LIMIT 1", Long.class);

        call(POST, "/api/tickets/" + ticket + "/deliver", station, null).andExpect(status().isNoContent());

        call(GET, "/api/stations/KITCHEN/tickets", station, null).andExpect(jsonPath("$.tickets.length()").value(0));
        call(GET, "/api/bills/" + bill, waiter, null)
                .andExpect(jsonPath("$.orders[0].tickets[0].lines[0].name").value("Gnocchi"));
        assertThat(jdbc.queryForObject("SELECT status FROM department_ticket WHERE id = ?", String.class, ticket))
                .isEqualTo("DELIVERED");
        assertThat(jdbc.queryForObject("SELECT delivered_by FROM department_ticket WHERE id = ?", Long.class, ticket))
                .isNotNull();
    }

    @Test
    void deliver_twice_isNoOpAndPublishesOnce() throws Exception {
        long ticket = pendingTicket();

        call(POST, "/api/tickets/" + ticket + "/deliver", station, null).andExpect(status().isNoContent());
        call(POST, "/api/tickets/" + ticket + "/deliver", station, null).andExpect(status().isNoContent());

        assertThat(ticketEvents()).isEqualTo(1);
    }

    @Test
    void undo_afterDeliver_clearsDeliveryAndPublishes() throws Exception {
        long ticket = pendingTicket();
        call(POST, "/api/tickets/" + ticket + "/deliver", station, null);
        events.clear();

        call(POST, "/api/tickets/" + ticket + "/undo", station, null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT delivered_at FROM department_ticket WHERE id = ?",
                java.sql.Timestamp.class, ticket)).isNull();
        assertThat(ticketEvents()).isEqualTo(1);
    }

    @Test
    void undo_notDelivered_isNoOp() throws Exception {
        long ticket = pendingTicket();

        call(POST, "/api/tickets/" + ticket + "/undo", station, null).andExpect(status().isNoContent());

        assertThat(ticketEvents()).isZero();
    }

    @Test
    void deliver_otherDepartmentStation_returns403() throws Exception {
        long ticket = pendingTicket();

        call(POST, "/api/tickets/" + ticket + "/deliver", barStation, null).andExpect(status().isForbidden());
        call(POST, "/api/tickets/" + ticket + "/undo", barStation, null).andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT status FROM department_ticket WHERE id = ?", String.class, ticket))
                .isEqualTo("PENDING");
    }

    @Test
    void deliver_byWaiterCashierAndAdmin_ok() throws Exception {
        long bill = openBill(table1);
        for (var session : new org.springframework.mock.web.MockHttpSession[] { waiter, cashier, admin }) {
            send(bill, null, gnocchi);
            long ticket = lastTicket("KITCHEN");
            call(POST, "/api/tickets/" + ticket + "/deliver", session, null).andExpect(status().isNoContent());
        }
    }

    @Test
    void deliver_unknownTicket_returns404() throws Exception {
        call(POST, "/api/tickets/999999/deliver", station, null).andExpect(status().isNotFound());
        call(POST, "/api/tickets/999999/undo", waiter, null).andExpect(status().isNotFound());
    }
}
