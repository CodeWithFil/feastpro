package it.codewithfil.festpro.festival;

import java.time.LocalDate;

/** What an admin sends to create or change a festival. Money is in cents. */
public record FestivalInput(String name, LocalDate startsOn, LocalDate endsOn, int coverCents, String billHeader,
        PaperFormat paperFormat, Integer paperWidthMm, Integer paperHeightMm, Long copyFromFestivalId) {
}
