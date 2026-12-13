package it.codewithfil.festpro.reports;

import it.codewithfil.festpro.festival.BusinessDay;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.reports.ReportModel.DayReport;
import it.codewithfil.festpro.reports.ReportModel.FestivalReport;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the evening summary is for the cashier and above, the final report for the admin. */
@RestController
class ReportController {

    private final ReportService reports;
    private final FestivalService festivals;
    private final BusinessDay days;
    private final Clock clock;

    ReportController(ReportService reports, FestivalService festivals, BusinessDay days, Clock clock) {
        this.reports = reports;
        this.festivals = festivals;
        this.days = days;
        this.clock = clock;
    }

    @GetMapping("/api/reports/day")
    DayReport day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        var wanted = day != null ? day : days.of(Instant.now(clock));
        return reports.day(festivals.activeFestival().getId(), wanted);
    }

    @GetMapping("/api/reports/festival/{id}")
    FestivalReport festival(@PathVariable long id) {
        return reports.festival(id);
    }
}
