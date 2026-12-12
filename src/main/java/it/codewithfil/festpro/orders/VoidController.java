package it.codewithfil.festpro.orders;

import it.codewithfil.festpro.auth.AppPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the cashier and above. */
@RestController
class VoidController {

    private final VoidService voids;

    VoidController(VoidService voids) {
        this.voids = voids;
    }

    @PostMapping("/api/order-lines/{id}/void")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void voidLine(@AuthenticationPrincipal AppPrincipal user, @PathVariable long id, @RequestBody VoidInput input) {
        voids.voidLine(user.id(), id, input);
    }
}
