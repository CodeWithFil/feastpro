package it.codewithfil.festpro.stations;

import it.codewithfil.festpro.auth.AppPrincipal;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.orders.DepartmentTicketRepository;
import it.codewithfil.festpro.realtime.ChangeEvent;
import java.time.Clock;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Delivering a ticket and taking the delivery back. Both are safe to repeat. */
@Service
@Transactional
public class StationService {

    private final DepartmentTicketRepository tickets;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    StationService(DepartmentTicketRepository tickets, ApplicationEventPublisher events, Clock clock) {
        this.tickets = tickets;
        this.events = events;
        this.clock = clock;
    }

    /** A station only works on its own department. Everyone else the route lets in may act on both. */
    public static void checkDepartment(AppPrincipal actor, Department department) {
        if (actor.role() == Role.STATION && actor.department() != department) {
            throw new AccessDeniedException("Reparto non consentito.");
        }
    }

    public void deliver(AppPrincipal actor, long ticketId) {
        var ticket = tickets.lockById(ticketId).orElseThrow(() -> new ConfigNotFoundException("Scheda non trovata."));
        checkDepartment(actor, ticket.getDepartment());
        if (ticket.deliver(actor.id(), Instant.now(clock))) {
            tickets.saveAndFlush(ticket);
            events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TICKETS, ticket.getDepartment()));
        }
    }

    public void undo(AppPrincipal actor, long ticketId) {
        var ticket = tickets.lockById(ticketId).orElseThrow(() -> new ConfigNotFoundException("Scheda non trovata."));
        checkDepartment(actor, ticket.getDepartment());
        if (ticket.undoDelivery()) {
            tickets.saveAndFlush(ticket);
            events.publishEvent(new ChangeEvent(ChangeEvent.Kind.TICKETS, ticket.getDepartment()));
        }
    }
}
