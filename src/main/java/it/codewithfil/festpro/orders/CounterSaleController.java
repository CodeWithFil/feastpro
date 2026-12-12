package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.auth.AppPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the cashier and above. */
@RestController
class CounterSaleController {

    private final CounterSaleService sales;

    CounterSaleController(CounterSaleService sales) {
        this.sales = sales;
    }

    @PostMapping("/api/counter-sales")
    ResponseEntity<BillView> sell(@AuthenticationPrincipal AppPrincipal user, @RequestBody OrderInput input) {
        var sale = sales.create(user.id(), input);
        return ResponseEntity.status(sale.created() ? HttpStatus.CREATED : HttpStatus.OK).body(sale.bill());
    }
}
