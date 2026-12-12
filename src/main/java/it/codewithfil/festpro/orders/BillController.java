package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.auth.AppPrincipal;
import it.codewithfil.festpro.auth.Role;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Access is limited to WAITER and above by the rule for /api/** in SecurityConfig. */
@RestController
class BillController {

    record BillSummary(long id, Long tableId, BillStatus status, int covers) {
        static BillSummary of(Bill bill) {
            return new BillSummary(bill.getId(), bill.getTableId(), bill.getStatus(), bill.getCovers());
        }
    }

    record OpenInput(int covers) {
    }

    private final BillService bills;

    BillController(BillService bills) {
        this.bills = bills;
    }

    record CoversInput(int covers) {
    }

    record MoveInput(long tableId) {
    }

    @GetMapping("/api/bills/{id}")
    BillView read(@AuthenticationPrincipal AppPrincipal user, @PathVariable long id) {
        return bills.view(id, user.role() != Role.WAITER);
    }

    @PutMapping("/api/bills/{id}/covers")
    BillSummary covers(@AuthenticationPrincipal AppPrincipal user, @PathVariable long id,
            @RequestBody CoversInput input) {
        return BillSummary.of(bills.changeCovers(user.role(), id, input.covers()));
    }

    @PostMapping("/api/bills/{id}/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void request(@PathVariable long id) {
        bills.requestBill(id);
    }

    @PostMapping("/api/bills/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void move(@PathVariable long id, @RequestBody MoveInput input) {
        bills.move(id, input.tableId());
    }

    @PostMapping("/api/bills/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@AuthenticationPrincipal AppPrincipal user, @PathVariable long id) {
        bills.cancel(user.id(), id);
    }

    @PostMapping("/api/tables/{tableId}/bill")
    @ResponseStatus(HttpStatus.CREATED)
    BillSummary open(@AuthenticationPrincipal AppPrincipal waiter, @PathVariable long tableId,
            @RequestBody OpenInput input) {
        return BillSummary.of(bills.open(waiter.id(), tableId, input.covers()));
    }
}
