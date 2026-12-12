package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.auth.AppPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @PostMapping("/api/tables/{tableId}/bill")
    @ResponseStatus(HttpStatus.CREATED)
    BillSummary open(@AuthenticationPrincipal AppPrincipal waiter, @PathVariable long tableId,
            @RequestBody OpenInput input) {
        return BillSummary.of(bills.open(waiter.id(), tableId, input.covers()));
    }
}
