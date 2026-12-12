package it.codewithfil.festpro.festival;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The business day ends at 04:00 local time: orders after midnight belong to the evening before. */
@Component
public class BusinessDay {

    private static final LocalTime CUT = LocalTime.of(4, 0);

    private final ZoneId zone;

    BusinessDay(@Value("${festpro.zone:Europe/Rome}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    public LocalDate of(Instant instant) {
        return instant.atZone(zone).minusHours(CUT.getHour()).toLocalDate();
    }

    /** First instant of the day. */
    public Instant start(LocalDate day) {
        return day.atTime(CUT).atZone(zone).toInstant();
    }

    /** First instant of the next day. */
    public Instant end(LocalDate day) {
        return start(day.plusDays(1));
    }
}
