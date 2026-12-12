package it.codewithfil.festpro.stations;

import it.codewithfil.festpro.auth.AppPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: deliver and undo for STATION and WAITER up, the pending list for WAITER up. */
@RestController
class TicketController {

    private final StationService stations;
    private final TicketQueryService queries;

    TicketController(StationService stations, TicketQueryService queries) {
        this.stations = stations;
        this.queries = queries;
    }

    @GetMapping("/api/tickets/pending")
    TicketCard.Queue pending() {
        return queries.pending();
    }

    @PostMapping("/api/tickets/{id}/deliver")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deliver(@AuthenticationPrincipal AppPrincipal actor, @PathVariable long id) {
        stations.deliver(actor, id);
    }

    @PostMapping("/api/tickets/{id}/undo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void undo(@AuthenticationPrincipal AppPrincipal actor, @PathVariable long id) {
        stations.undo(actor, id);
    }
}
