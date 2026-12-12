package it.codewithfil.festpro.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import it.codewithfil.festpro.AdminApiTest;
import it.codewithfil.festpro.festival.FestivalRepository;
import it.codewithfil.festpro.realtime.ChangeEvent;
import it.codewithfil.festpro.realtime.ChangeEvent.Kind;
import it.codewithfil.festpro.stations.Department;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class ChangeEventsTest extends AdminApiTest {

    @Autowired
    FestivalRepository festivals;

    @Autowired
    ApplicationEvents events;

    private long table;
    private long gnocchi;
    private long acqua;

    @BeforeEach
    void setUpData() throws Exception {
        festivals.deleteAll();
        festivals.flush();
        long festival = newFestival("Sagra");
        long area = newArea(festival, "Sala");
        table = newTable(festival, area, 1, 6);
        long cat = idOf(asAdmin(POST, "/api/admin/festivals/" + festival + "/categories", "{\"name\":\"Tutto\"}"));
        gnocchi = idOf(asAdmin(POST, "/api/admin/categories/" + cat + "/products",
                "{\"name\":\"Gnocchi\",\"priceCents\":850,\"department\":\"KITCHEN\",\"available\":true}"));
        acqua = idOf(asAdmin(POST, "/api/admin/categories/" + cat + "/products",
                "{\"name\":\"Acqua\",\"priceCents\":100,\"department\":\"BAR\",\"available\":true}"));
    }

    private List<ChangeEvent> published() {
        return events.stream(ChangeEvent.class).toList();
    }

    private long openBill() throws Exception {
        long bill = idOf(call(POST, "/api/tables/" + table + "/bill", waiter, "{\"covers\":2}"));
        events.clear();
        return bill;
    }

    @Test
    void billActions_publishTablesEvent() throws Exception {
        events.clear();
        long bill = idOf(call(POST, "/api/tables/" + table + "/bill", waiter, "{\"covers\":2}"));
        assertThat(published()).containsExactly(new ChangeEvent(Kind.TABLES, null));

        events.clear();
        call(PUT, "/api/bills/" + bill + "/covers", waiter, "{\"covers\":3}");
        call(POST, "/api/bills/" + bill + "/request", waiter, null);
        call(POST, "/api/bills/" + bill + "/cancel", waiter, null);
        assertThat(published()).containsExactly(new ChangeEvent(Kind.TABLES, null),
                new ChangeEvent(Kind.TABLES, null), new ChangeEvent(Kind.TABLES, null));
    }

    @Test
    void submit_publishesTablesAndOneTicketsEventPerDepartment() throws Exception {
        long bill = openBill();

        call(POST, "/api/bills/" + bill + "/orders", waiter, """
                {"clientUuid":"%s","lines":[{"productId":%d,"qty":1},{"productId":%d,"qty":2}]}"""
                .formatted(UUID.randomUUID(), gnocchi, acqua));

        assertThat(published()).containsExactlyInAnyOrder(new ChangeEvent(Kind.TABLES, null),
                new ChangeEvent(Kind.TICKETS, Department.KITCHEN), new ChangeEvent(Kind.TICKETS, Department.BAR));
    }

    @Test
    void repeatedSubmit_publishesNothing() throws Exception {
        long bill = openBill();
        var body = """
                {"clientUuid":"%s","lines":[{"productId":%d,"qty":1}]}""".formatted(UUID.randomUUID(), gnocchi);
        call(POST, "/api/bills/" + bill + "/orders", waiter, body);
        events.clear();

        call(POST, "/api/bills/" + bill + "/orders", waiter, body);

        assertThat(published()).isEmpty();
    }
}
