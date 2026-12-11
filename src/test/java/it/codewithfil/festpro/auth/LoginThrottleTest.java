package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2027-08-01T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final TestClock clock = new TestClock();
    private final LoginThrottle throttle = new LoginThrottle(clock);

    private boolean attempt() {
        return throttle.tryAcquire("mario", "10.0.0.1");
    }

    private void fiveFailures() {
        for (int i = 0; i < 5; i++) {
            assertThat(attempt()).isTrue();
        }
    }

    @Test
    void sixthAttempt_within5s_rejected() {
        fiveFailures();
        clock.advance(Duration.ofSeconds(4));

        assertThat(attempt()).isFalse();
    }

    @Test
    void sixthAttempt_after5s_admitted() {
        fiveFailures();
        clock.advance(Duration.ofSeconds(5));

        assertThat(attempt()).isTrue();
        assertThat(attempt()).isFalse();
    }

    @Test
    void rejectedAttempt_doesNotExtendTheWait() {
        fiveFailures();
        clock.advance(Duration.ofSeconds(3));
        attempt();
        clock.advance(Duration.ofSeconds(2));

        assertThat(attempt()).isTrue();
    }

    @Test
    void success_resetsCount() {
        fiveFailures();
        throttle.reset("mario", "10.0.0.1");

        fiveFailures();
    }

    @Test
    void otherAddress_notAffected() {
        fiveFailures();

        assertThat(throttle.tryAcquire("mario", "10.0.0.2")).isTrue();
    }

    @Test
    void idleFor12Hours_startsAgain() {
        fiveFailures();
        clock.advance(Duration.ofHours(12));

        fiveFailures();
    }

    @Test
    void parallelAttempts_admitOnlyFive() throws Exception {
        try (var pool = Executors.newFixedThreadPool(50)) {
            var tasks = IntStream.range(0, 50).mapToObj(i -> pool.submit(this::attempt)).toList();
            int admitted = 0;
            for (var task : tasks) {
                admitted += task.get() ? 1 : 0;
            }
            assertThat(admitted).isEqualTo(5);
        }
    }
}
