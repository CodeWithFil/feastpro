package it.codewithfil.festpro.stations;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;

class StationVoidTest extends StationFixture {

    private static final String KITCHEN = "/api/stations/KITCHEN/tickets";

    private void voidLine(long line, int qty) throws Exception {
        call(POST, "/api/order-lines/" + line + "/void", cashier, "{\"qty\":" + qty + ",\"reason\":\"errore\"}");
    }

    @Test
    void queue_fullyVoidedTicket_disappears() throws Exception {
        sendLine(openBill(table1), gnocchi, 2);

        voidLine(lineOf(gnocchi), 2);

        call(GET, KITCHEN, station, null).andExpect(jsonPath("$.tickets.length()").value(0));
        call(GET, "/api/tickets/pending", waiter, null).andExpect(jsonPath("$.tickets.length()").value(0));
    }

    @Test
    void queue_partlyVoided_showsVoidedQty() throws Exception {
        sendLine(openBill(table1), gnocchi, 3);

        voidLine(lineOf(gnocchi), 1);

        call(GET, KITCHEN, station, null)
                .andExpect(jsonPath("$.tickets.length()").value(1))
                .andExpect(jsonPath("$.tickets[0].lines[0].qty").value(3))
                .andExpect(jsonPath("$.tickets[0].lines[0].voidedQty").value(1));
    }

    @Test
    void queue_ticketWithOneLineLeft_staysWithVoidedLineMarked() throws Exception {
        long bill = openBill(table1);
        send(bill, null, gnocchi, acqua);
        send(bill, null, gnocchi);

        voidLine(lineOf(gnocchi), 1);

        call(GET, KITCHEN, station, null).andExpect(jsonPath("$.tickets.length()").value(1));
        call(GET, "/api/stations/BAR/tickets", barStation, null).andExpect(jsonPath("$.tickets.length()").value(1));
    }
}
