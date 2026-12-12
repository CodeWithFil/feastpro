package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.stations.Department;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MeController {

    record Me(String username, Role role, Department department) {
    }

    @GetMapping("/api/me")
    Me me(@AuthenticationPrincipal AppPrincipal user) {
        return new Me(user.username(), user.role(), user.department());
    }
}
