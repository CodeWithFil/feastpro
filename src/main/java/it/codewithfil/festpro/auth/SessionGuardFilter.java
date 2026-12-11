package it.codewithfil.festpro.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ends a session 12 hours after login, or as soon as the user is disabled or gets a new secret.
 * Holds back a user who still has to change the first password.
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
        if (authentication == null || !(authentication.getPrincipal() instanceof AppPrincipal principal)) {
            chain.doFilter(request, response);
            return;
        }
        var user = currentUser(principal).orElse(null);
        if (user != null) {
            if (user.isMustChangePassword() && !allowedBeforePasswordChange(request)) {
                sendToPasswordChange(request, response);
            } else {
                chain.doFilter(request, response);
            }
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

    private Optional<User> currentUser(AppPrincipal principal) {
        if (!clock.instant().isBefore(principal.loginAt().plus(SHIFT))) {
            return Optional.empty();
        }
        return users.findById(principal.id())
                .filter(user -> user.isActive() && user.getSecretHash().equals(principal.secretStamp()));
    }

    private static boolean allowedBeforePasswordChange(HttpServletRequest request) {
        var path = request.getRequestURI().substring(request.getContextPath().length());
        return path.equals("/change-password") || path.equals("/api/me/password") || path.equals("/logout")
                || path.startsWith("/css/") || path.startsWith("/js/");
    }

    private static void sendToPasswordChange(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (SecurityConfig.isApi(request)) {
            Problems.write(response, HttpStatus.FORBIDDEN, "Prima devi cambiare la password.");
        } else {
            response.sendRedirect(request.getContextPath() + "/change-password");
        }
    }
}
