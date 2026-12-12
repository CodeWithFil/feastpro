package it.codewithfil.festpro.festival;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class BusinessDayTest {

    private final BusinessDay days = new BusinessDay("Europe/Rome");

    @Test
    void afterMidnight_belongsToPreviousDay() {
        // 01:30 local on 2 August is still the evening of 1 August.
        assertThat(days.of(Instant.parse("2027-08-01T23:30:00Z"))).isEqualTo(LocalDate.of(2027, 8, 1));
        assertThat(days.of(Instant.parse("2027-08-02T01:59:59Z"))).isEqualTo(LocalDate.of(2027, 8, 1));
    }

    @Test
    void fromFourInTheMorning_isTheNewDay() {
        assertThat(days.of(Instant.parse("2027-08-02T02:00:00Z"))).isEqualTo(LocalDate.of(2027, 8, 2));
    }

    @Test
    void range_coversFourToFour() {
        var day = LocalDate.of(2027, 8, 1);
        assertThat(days.start(day)).isEqualTo(Instant.parse("2027-08-01T02:00:00Z"));
        assertThat(days.end(day)).isEqualTo(Instant.parse("2027-08-02T02:00:00Z"));
    }
}
