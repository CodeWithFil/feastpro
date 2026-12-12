package it.codewithfil.festpro.stations;

import static org.springframework.http.HttpMethod.POST;

import it.codewithfil.festpro.AdminApiTest;
import it.codewithfil.festpro.festival.FestivalRepository;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** A festival with two tables and one product per department, for the tests of queues and deliveries. */
public abstract class StationFixture extends AdminApiTest {

    @Autowired
    protected FestivalRepository festivals;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected EntityManager entities;

    protected long table1;
    protected long table2;
    protected long gnocchi;
    protected long acqua;

    @BeforeEach
    protected void setUpFestival() throws Exception {
        festivals.deleteAll();
        festivals.flush();
        long festival = newFestival("Sagra");
        long area = newArea(festival, "Sala");
        table1 = newTable(festival, area, 1, 6);
        table2 = newTable(festival, area, 2, 4);
        long cat = idOf(asAdmin(POST, "/api/admin/festivals/" + festival + "/categories", "{\"name\":\"Tutto\"}"));
        gnocchi = idOf(asAdmin(POST, "/api/admin/categories/" + cat + "/products",
                "{\"name\":\"Gnocchi\",\"priceCents\":850,\"department\":\"KITCHEN\",\"available\":true}"));
        acqua = idOf(asAdmin(POST, "/api/admin/categories/" + cat + "/products",
                "{\"name\":\"Acqua\",\"priceCents\":100,\"department\":\"BAR\",\"available\":true}"));
    }

    protected long openBill(long table) throws Exception {
        return idOf(call(POST, "/api/tables/" + table + "/bill", waiter, "{\"covers\":2}"));
    }

    /** Sends an order with one portion of each product, optionally with a note on the first one. */
    protected void send(long bill, String note, long... products) throws Exception {
        var lines = new StringBuilder();
        for (int i = 0; i < products.length; i++) {
            lines.append(i > 0 ? "," : "").append("{\"productId\":").append(products[i]).append(",\"qty\":1");
            if (i == 0 && note != null) {
                lines.append(",\"note\":\"").append(note).append('"');
            }
            lines.append('}');
        }
        call(POST, "/api/bills/" + bill + "/orders", waiter,
                "{\"clientUuid\":\"%s\",\"lines\":[%s]}".formatted(UUID.randomUUID(), lines));
    }

    /** The newest ticket of a department. */
    protected long lastTicket(String department) {
        return jdbc.queryForObject(
                "SELECT MAX(id) FROM department_ticket WHERE department = ?", Long.class, department);
    }

    /** Sends an order with one line of the given quantity. */
    protected void sendLine(long bill, long product, int qty) throws Exception {
        call(POST, "/api/bills/" + bill + "/orders", waiter, "{\"clientUuid\":\"%s\",\"lines\":[{\"productId\":%d,\"qty\":%d}]}"
                .formatted(UUID.randomUUID(), product, qty));
    }

    /** The newest order line of a product. */
    protected long lineOf(long product) {
        return jdbc.queryForObject("SELECT MAX(id) FROM order_line WHERE product_id = ?", Long.class, product);
    }
}
