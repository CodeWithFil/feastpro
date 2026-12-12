package it.codewithfil.festpro.stations;

import it.codewithfil.festpro.auth.AppPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: /api/stations/** is for STATION and ADMIN, and a station gets its own queue. */
@RestController
class StationController {

    private final TicketQueryService queries;

    StationController(TicketQueryService queries) {
        this.queries = queries;
    }

    @GetMapping("/api/stations/{department}/tickets")
    TicketCard.Queue queue(@AuthenticationPrincipal AppPrincipal actor, @PathVariable Department department) {
        StationService.checkDepartment(actor, department);
        return queries.queueOf(department);
    }
}
