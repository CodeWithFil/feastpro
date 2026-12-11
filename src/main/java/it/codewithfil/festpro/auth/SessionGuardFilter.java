package it.codewithfil.festpro.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ends a session 12 hours after login, or as soon as the user is disabled or gets a new secret.
 * Not a bean on purpose: it belongs to the security chain only.
 */
class SessionGuardFilter extends OncePerRequestFilter {

    private static final Duration SHIFT = Duration.ofHours(12);

    private final UserRepository users;
    private final Clock clock;

    SessionGuardFilter(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AppPrincipal principal)
                || stillValid(principal)) {
            chain.doFilter(request, response);
            return;
        }
        SecurityContextHolder.clearContext();
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        if (SecurityConfig.isApi(request)) {
            Problems.write(response, HttpStatus.UNAUTHORIZED, "Devi accedere.");
        } else {
            response.sendRedirect(request.getContextPath() + "/login");
        }
    }

    private boolean stillValid(AppPrincipal principal) {
        return clock.instant().isBefore(principal.loginAt().plus(SHIFT))
                && users.findById(principal.id())
                        .filter(user -> user.isActive() && user.getSecretHash().equals(principal.secretStamp()))
                        .isPresent();
    }
}
