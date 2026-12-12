package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.stations.Department;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class PageController {

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/admin/users")
    String adminUsers() {
        return "admin/users";
    }

    @GetMapping("/change-password")
    String changePassword() {
        return "change-password";
    }

    @GetMapping("/")
    String home(@AuthenticationPrincipal AppPrincipal user, Model model) {
        model.addAttribute("username", user.username());
        model.addAttribute("isAdmin", user.role() == Role.ADMIN);
        model.addAttribute("roleName", switch (user.role()) {
            case WAITER -> "cameriere";
            case CASHIER -> "cassa";
            case ADMIN -> "responsabile";
            case STATION -> user.department() == Department.KITCHEN ? "postazione cucina" : "postazione bar";
        });
        return "home";
    }
}
