package it.codewithfil.festpro.stations;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class StationQueueTest extends StationFixture {

    private static final String KITCHEN = "/api/stations/KITCHEN/tickets";
    private static final String BAR = "/api/stations/BAR/tickets";

    @Test
    void queue_showsOnlyOwnDepartmentLines() throws Exception {
        send(openBill(table1), null, gnocchi, acqua);

        call(GET, KITCHEN, station, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.tickets.length()").value(1))
                .andExpect(jsonPath("$.tickets[0].department").value("KITCHEN"))
                .andExpect(jsonPath("$.tickets[0].lines.length()").value(1))
                .andExpect(jsonPath("$.tickets[0].lines[0].name").value("Gnocchi"));
        call(GET, BAR, barStation, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.tickets.length()").value(1))
                .andExpect(jsonPath("$.tickets[0].lines[0].name").value("Acqua"));
    }

    @Test
    void queue_ordersByArrival_addendumGoesLast() throws Exception {
        long first = openBill(table1);
        long second = openBill(table2);
        send(first, null, gnocchi);
        send(second, null, gnocchi);
        send(first, null, gnocchi);

        call(GET, KITCHEN, station, null)
                .andExpect(jsonPath("$.tickets.length()").value(3))
                .andExpect(jsonPath("$.tickets[0].tableNumber").value(1))
                .andExpect(jsonPath("$.tickets[1].tableNumber").value(2))
                .andExpect(jsonPath("$.tickets[2].tableNumber").value(1))
                .andExpect(jsonPath("$.tickets[2].id").value(lastTicket("KITCHEN")));
    }

    @Test
    void queue_afterDeliverUndo_ticketReturnsToItsPlace() throws Exception {
        long bill = openBill(table1);
        send(bill, null, gnocchi);
        long oldest = lastTicket("KITCHEN");
        send(openBill(table2), null, gnocchi);

        call(POST, "/api/tickets/" + oldest + "/deliver", station, null).andExpect(status().isNoContent());
        call(GET, KITCHEN, station, null).andExpect(jsonPath("$.tickets.length()").value(1));
        call(POST, "/api/tickets/" + oldest + "/undo", station, null).andExpect(status().isNoContent());

        call(GET, KITCHEN, station, null)
                .andExpect(jsonPath("$.tickets.length()").value(2))
                .andExpect(jsonPath("$.tickets[0].id").value(oldest));
    }

    @Test
    void queue_includesTicketsOfPaidBill() throws Exception {
        long bill = openBill(table1);
        send(bill, null, gnocchi);
        jdbc.update("UPDATE bill SET status = 'PAID' WHERE id = ?", bill);
        entities.clear();

        call(GET, KITCHEN, station, null).andExpect(jsonPath("$.tickets.length()").value(1));
        call(GET, "/api/tickets/pending", waiter, null).andExpect(jsonPath("$.tickets.length()").value(1));
    }

    @Test
    void queue_otherDepartmentOrOtherRole_returns403() throws Exception {
        call(GET, BAR, station, null).andExpect(status().isForbidden());
        call(GET, KITCHEN, barStation, null).andExpect(status().isForbidden());
        call(GET, KITCHEN, waiter, null).andExpect(status().isForbidden());
        call(GET, KITCHEN, cashier, null).andExpect(status().isForbidden());
    }

    @Test
    void queue_admin_seesBothDepartments() throws Exception {
        call(GET, KITCHEN, admin, null).andExpect(status().isOk());
        call(GET, BAR, admin, null).andExpect(status().isOk());
    }

    @Test
    void card_showsTableWaiterTimeLinesAndNotes() throws Exception {
        send(openBill(table1), "senza sale", gnocchi);

        call(GET, KITCHEN, station, null)
                .andExpect(jsonPath("$.serverTime").exists())
                .andExpect(jsonPath("$.tickets[0].tableNumber").value(1))
                .andExpect(jsonPath("$.tickets[0].counterNumber").doesNotExist())
                .andExpect(jsonPath("$.tickets[0].waiter").value("cameriere.prova"))
                .andExpect(jsonPath("$.tickets[0].createdAt").exists())
                .andExpect(jsonPath("$.tickets[0].lines[0].qty").value(1))
                .andExpect(jsonPath("$.tickets[0].lines[0].note").value("senza sale"));
    }

    @Test
    void card_movedBill_showsNewTable() throws Exception {
        long bill = openBill(table1);
        send(bill, null, gnocchi);
        call(POST, "/api/bills/" + bill + "/move", waiter, "{\"tableId\":" + table2 + "}");

        call(GET, KITCHEN, station, null).andExpect(jsonPath("$.tickets[0].tableNumber").value(2));
    }

    @Test
    void pending_showsBothDepartments_forWaitersAndAbove() throws Exception {
        send(openBill(table1), null, gnocchi, acqua);

        call(GET, "/api/tickets/pending", waiter, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.tickets.length()").value(2))
                .andExpect(jsonPath("$.serverTime").exists());
        call(GET, "/api/tickets/pending", cashier, null).andExpect(status().isOk());
        call(GET, "/api/tickets/pending", station, null).andExpect(status().isForbidden());
    }

    @Test
    void endpoints_anonymous_returns401() throws Exception {
        call(GET, KITCHEN, null, null).andExpect(status().isUnauthorized());
        call(GET, "/api/tickets/pending", null, null).andExpect(status().isUnauthorized());
        call(POST, "/api/tickets/1/deliver", null, null).andExpect(status().isUnauthorized());
        call(POST, "/api/tickets/1/undo", null, null).andExpect(status().isUnauthorized());
    }
}
