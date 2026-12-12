package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.stations.Department;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Access is limited to ADMIN by the rule for /api/admin/** in SecurityConfig. */
@RestController
class AdminUserController {

    record UserView(long id, String username, Role role, Department department, boolean active) {
        static UserView of(User user) {
            return new UserView(user.getId(), user.getUsername(), user.getRole(), user.getDepartment(),
                    user.isActive());
        }
    }

    record NewUser(String username, String secret, Role role, Department department) {
    }

    record ActiveChange(boolean active) {
    }

    record SecretChange(String secret) {
    }

    private final UserService users;

    AdminUserController(UserService users) {
        this.users = users;
    }

    @GetMapping("/api/admin/users")
    List<UserView> list() {
        return users.list().stream().map(UserView::of).toList();
    }

    @PostMapping("/api/admin/users")
    @ResponseStatus(HttpStatus.CREATED)
    UserView create(@AuthenticationPrincipal AppPrincipal admin, @RequestBody NewUser request) {
        return UserView.of(users.createAs(admin.id(), request.username(), request.secret(), request.role(),
                request.department()));
    }

    @PutMapping("/api/admin/users/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setActive(@AuthenticationPrincipal AppPrincipal admin, @PathVariable long id,
            @RequestBody ActiveChange change) {
        users.setActive(admin.id(), id, change.active());
    }

    @PutMapping("/api/admin/users/{id}/secret")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetSecret(@AuthenticationPrincipal AppPrincipal admin, @PathVariable long id,
            @RequestBody SecretChange change) {
        users.resetSecret(admin.id(), id, change.secret());
    }
}
