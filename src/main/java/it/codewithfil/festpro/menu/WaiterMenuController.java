package it.codewithfil.festpro.menu;

import it.codewithfil.festpro.festival.FestivalService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The menu of the active festival for the waiter's phone. Access: WAITER and above. */
@RestController
class WaiterMenuController {

    private final FestivalService festivals;
    private final MenuService menu;

    WaiterMenuController(FestivalService festivals, MenuService menu) {
        this.festivals = festivals;
        this.menu = menu;
    }

    @GetMapping("/api/menu")
    List<MenuController.CategoryView> menu() {
        return menu.menu(festivals.activeFestival().getId()).stream()
                .map(c -> MenuController.CategoryView.of(c.category(), c.products())).toList();
    }
}
