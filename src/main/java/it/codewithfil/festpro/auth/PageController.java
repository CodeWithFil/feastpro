package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.stations.Department;
import it.codewithfil.festpro.stations.StationService;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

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

    @GetMapping("/admin/festival")
    String adminFestival() {
        return "admin/festival";
    }

    @GetMapping("/admin/tables")
    String adminTables() {
        return "admin/tables";
    }

    @GetMapping("/admin/menu")
    String adminMenu() {
        return "admin/menu";
    }

    @GetMapping("/waiter")
    String waiterTables() {
        return "waiter/tables";
    }

    @GetMapping("/cashier")
    String cashierDashboard() {
        return "cashier/dashboard";
    }

    @GetMapping("/cashier/bills/{id}")
    String cashierBill(@AuthenticationPrincipal AppPrincipal user, @PathVariable long id, Model model) {
        model.addAttribute("billId", id);
        model.addAttribute("isAdmin", user.role() == Role.ADMIN);
        return "cashier/bill";
    }

    @GetMapping("/cashier/counter")
    String cashierCounter() {
        return "cashier/counter";
    }

    @GetMapping("/cashier/summary")
    String cashierSummary() {
        return "cashier/summary";
    }

    @GetMapping("/admin/report")
    String adminReport() {
        return "admin/report";
    }

    @GetMapping("/cashier/archive")
    String cashierArchive() {
        return "cashier/archive";
    }

    @GetMapping("/cashier/availability")
    String cashierAvailability() {
        return "cashier/availability";
    }

    @GetMapping("/waiter/pending")
    String waiterPending() {
        return "waiter/pending";
    }

    @GetMapping("/waiter/bills/{id}")
    String waiterBill(@PathVariable long id, Model model) {
        model.addAttribute("billId", id);
        return "waiter/bill";
    }

    /** The department screen. A station only gets its own; the page itself reads the queue through the API. */
    @GetMapping("/station/{department}")
    String stationScreen(@AuthenticationPrincipal AppPrincipal user, @PathVariable String department, Model model) {
        Department wanted;
        try {
            wanted = Department.valueOf(department.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        StationService.checkDepartment(user, wanted);
        model.addAttribute("department", wanted.name());
        model.addAttribute("departmentTitle", titleOf(wanted));
        return "station/screen";
    }

    private static String titleOf(Department department) {
        return department == Department.KITCHEN ? "Cucina" : "Bar";
    }

    private static StationLink link(Department department) {
        return new StationLink(titleOf(department), "/station/" + department.name().toLowerCase(Locale.ROOT));
    }

    public record StationLink(String title, String path) {
    }

    @GetMapping("/change-password")
    String changePassword() {
        return "change-password";
    }

    @GetMapping("/")
    String home(@AuthenticationPrincipal AppPrincipal user, Model model) {
        model.addAttribute("username", user.username());
        model.addAttribute("isAdmin", user.role() == Role.ADMIN);
        model.addAttribute("isWaiter", user.role() != Role.STATION);
        model.addAttribute("isCashier", user.role() == Role.CASHIER || user.role() == Role.ADMIN);
        model.addAttribute("stations", switch (user.role()) {
            case STATION -> List.of(link(user.department()));
            case ADMIN -> List.of(link(Department.KITCHEN), link(Department.BAR));
            default -> List.<StationLink>of();
        });
        model.addAttribute("roleName", switch (user.role()) {
            case WAITER -> "cameriere";
            case CASHIER -> "cassa";
            case ADMIN -> "responsabile";
            case STATION -> user.department() == Department.KITCHEN ? "postazione cucina" : "postazione bar";
        });
        return "home";
    }
}
