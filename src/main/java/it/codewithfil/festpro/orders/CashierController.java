package it.codewithfil.festpro.orders;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the cashier and above. */
@RestController
class CashierController {

    private final CashierQueryService queries;

    CashierController(CashierQueryService queries) {
        this.queries = queries;
    }

    @GetMapping("/api/cashier/bills")
    List<CashierQueryService.OpenRow> open() {
        return queries.open();
    }

    @GetMapping("/api/archive/bills")
    List<CashierQueryService.ArchiveRow> archive(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        return queries.archive(day);
    }
}
