package it.codewithfil.festpro.reports;

import it.codewithfil.festpro.festival.BusinessDay;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.reports.ReportModel.DayReport;
import it.codewithfil.festpro.reports.ReportModel.FestivalReport;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the evening summary is for the cashier and above, the final report for the admin. */
@RestController
class ReportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ReportService reports;
    private final ReportCsv csv;
    private final FestivalService festivals;
    private final BusinessDay days;
    private final Clock clock;

    ReportController(ReportService reports, ReportCsv csv, FestivalService festivals, BusinessDay days, Clock clock) {
        this.reports = reports;
        this.csv = csv;
        this.festivals = festivals;
        this.days = days;
        this.clock = clock;
    }

    @GetMapping("/api/reports/day")
    DayReport day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        return reports.day(festivals.activeFestival().getId(), wanted(day));
    }

    @GetMapping("/api/reports/day/csv")
    ResponseEntity<byte[]> dayCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        var wanted = wanted(day);
        return csv(csv.day(reports.day(festivals.activeFestival().getId(), wanted)), "riepilogo-" + wanted + ".csv");
    }

    @GetMapping("/api/reports/festival/{id}/csv")
    ResponseEntity<byte[]> festivalCsv(@PathVariable long id) {
        return csv(csv.festival(reports.festival(id)), "report-festival-" + id + ".csv");
    }

    private LocalDate wanted(LocalDate day) {
        return day != null ? day : days.of(Instant.now(clock));
    }

    private static ResponseEntity<byte[]> csv(byte[] bytes, String name) {
        return ResponseEntity.ok().contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .cacheControl(CacheControl.noStore()).body(bytes);
    }

    @GetMapping("/api/reports/festival/{id}")
    FestivalReport festival(@PathVariable long id) {
        return reports.festival(id);
    }
}
