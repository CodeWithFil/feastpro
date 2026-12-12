package it.codewithfil.festpro.auth;

import java.time.Duration;
import java.time.Instant;

/** When a session still counts: the user is active, the secret is unchanged and the shift has not ended. */
public final class SessionRules {

    static final Duration SHIFT = Duration.ofHours(12);

    private SessionRules() {
    }

    public static boolean isValid(AppPrincipal principal, User user, Instant now) {
        return now.isBefore(principal.loginAt().plus(SHIFT)) && user.isActive()
                && user.getSecretHash().equals(principal.secretStamp());
    }
}
