package it.codewithfil.festpro.reports;

import static org.springframework.http.HttpMethod.POST;

import it.codewithfil.festpro.stations.StationFixture;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Orders and closings are moved to chosen local times (Europe/Rome) with plain SQL. */
abstract class ReportFixture extends StationFixture {

    protected static final String DAY1 = "2027-08-01";
    protected static final String DAY2 = "2027-08-02";

    /** Local time as the UTC value the database stores. */
    protected static LocalDateTime local(String isoLocal) {
        return LocalDateTime.parse(isoLocal).atZone(ZoneId.of("Europe/Rome")).withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    protected void orderedAt(long bill, String isoLocal) {
        jdbc.update("UPDATE customer_order SET created_at = ? WHERE bill_id = ?", local(isoLocal), bill);
        entities.clear();
    }

    protected void closeAt(long bill, String isoLocal) throws Exception {
        call(POST, "/api/bills/" + bill + "/close", cashier, null);
        jdbc.update("UPDATE bill SET closed_at = ? WHERE id = ?", local(isoLocal), bill);
        entities.clear();
    }

    protected void voidedAt(String isoLocal) {
        jdbc.update("UPDATE line_void SET voided_at = ?", local(isoLocal));
        entities.clear();
    }

    protected long festivalId() {
        return jdbc.queryForObject("SELECT id FROM festival", Long.class);
    }
}
