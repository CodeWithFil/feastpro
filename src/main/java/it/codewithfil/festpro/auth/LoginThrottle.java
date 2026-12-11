package it.codewithfil.festpro.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

/**
 * After 5 consecutive failures allows one attempt every 5 seconds, per username and device address.
 * An attempt counts as failed from the moment it is admitted, so parallel requests cannot slip through.
 * Kept in memory: a restart clears it.
 */
@Component
class LoginThrottle {

    private static final int FREE_ATTEMPTS = 5;
    private static final Duration WAIT = Duration.ofSeconds(5);
    private static final Duration FORGET_AFTER = Duration.ofHours(12);

    private record Key(String username, String address) {
    }

    private record Attempts(int count, Instant last) {
    }

    private final ConcurrentHashMap<Key, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;
    private volatile Instant nextCleanup = Instant.EPOCH;

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    boolean tryAcquire(String username, String address) {
        var now = clock.instant();
        forgetOldEntries(now);
        var admitted = new AtomicBoolean(true);
        attempts.compute(new Key(username, address), (key, previous) -> {
            if (previous == null || isStale(previous, now)) {
                return new Attempts(1, now);
            }
            if (previous.count() >= FREE_ATTEMPTS && now.isBefore(previous.last().plus(WAIT))) {
                admitted.set(false);
                return previous;
            }
            return new Attempts(previous.count() + 1, now);
        });
        return admitted.get();
    }

    void reset(String username, String address) {
        attempts.remove(new Key(username, address));
    }

    private boolean isStale(Attempts entry, Instant now) {
        return !now.isBefore(entry.last().plus(FORGET_AFTER));
    }

    private void forgetOldEntries(Instant now) {
        if (now.isBefore(nextCleanup)) {
            return;
        }
        nextCleanup = now.plus(Duration.ofHours(1));
        attempts.values().removeIf(entry -> isStale(entry, now));
    }
}
