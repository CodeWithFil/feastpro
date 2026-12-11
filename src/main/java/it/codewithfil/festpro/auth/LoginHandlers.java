package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditLog;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

@Component
class LoginHandlers {

    private final AuditLog audit;

    private final LoginThrottle throttle;

    LoginHandlers(AuditLog audit, LoginThrottle throttle) {
        this.audit = audit;
        this.throttle = throttle;
    }

    void succeeded(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        var user = (AppPrincipal) authentication.getPrincipal();
        throttle.reset(user.username(), request.getRemoteAddr());
        audit.record(AuditAction.LOGIN_SUCCESS, user.id(), user.username());
        response.sendRedirect(request.getContextPath() + "/");
    }

    void failed(HttpServletRequest request, HttpServletResponse response, AuthenticationException error)
            throws IOException {
        audit.record(AuditAction.LOGIN_FAILURE, null, UserService.normalize(request.getParameter("username")));
        response.sendRedirect(request.getContextPath() + "/login?error");
    }
}
