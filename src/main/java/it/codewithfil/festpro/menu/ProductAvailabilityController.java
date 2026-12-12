package it.codewithfil.festpro.menu;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the cashier and above mark products as sold out. */
@RestController
class ProductAvailabilityController {

    record AvailabilityInput(boolean available) {
    }

    private final MenuService menu;

    ProductAvailabilityController(MenuService menu) {
        this.menu = menu;
    }

    @PatchMapping("/api/products/{id}/availability")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void set(@PathVariable long id, @RequestBody AvailabilityInput input) {
        menu.setAvailable(id, input.available());
    }
}
