package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.auth.AppPrincipal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Access is limited to WAITER and above by the rule for /api/** in SecurityConfig. */
@RestController
class OrderController {

    record OrderResponse(long id, long billId, Instant createdAt, List<BillView.TicketView> tickets) {
    }

    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/api/bills/{billId}/orders")
    ResponseEntity<OrderResponse> submit(@AuthenticationPrincipal AppPrincipal waiter, @PathVariable long billId,
            @RequestBody OrderInput input) {
        var result = orders.submit(waiter.id(), billId, input);
        var view = orders.views(List.of(result.order())).getFirst();
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new OrderResponse(view.id(), billId, view.createdAt(), view.tickets()));
    }
}
