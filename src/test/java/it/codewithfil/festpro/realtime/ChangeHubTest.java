package it.codewithfil.festpro.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.auth.AppPrincipal;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.auth.UserService;
import it.codewithfil.festpro.realtime.ChangeEvent.Kind;
import it.codewithfil.festpro.stations.Department;
import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@SpringBootTest(properties = "festpro.stream.heartbeat-ms=3600000")
@Import(TestcontainersConfiguration.class)
@Transactional
class ChangeHubTest {

    private static final Instant T0 = Instant.parse("2027-08-01T10:00:00Z");

    /** An emitter that keeps what the hub sends instead of writing to a connection. */
    static class Recorder extends SseEmitter {
        final List<String> sent = new ArrayList<>();
        boolean completed;

        Recorder() {
            super(0L);
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            var text = new StringBuilder();
            builder.build().forEach(part -> text.append(part.getData()));
            sent.add(text.toString());
        }

        @Override
        public void complete() {
            completed = true;
        }

        long changes() {
            return sent.stream().filter(s -> s.contains("\"kind\"")).count();
        }

        long pings() {
            return sent.stream().filter(s -> !s.contains("\"kind\"")).count();
        }
    }

    @Autowired
    ChangeHub hub;

    @Autowired
    UserService users;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entities;

    @MockitoBean
    Clock clock;

    @BeforeEach
    void setClock() {
        when(clock.instant()).thenReturn(T0);
        hub.reset();
    }

    private AppPrincipal principal(String name, Role role, Department department) {
        var user = users.create(name, role == Role.WAITER ? "482913" : "password-" + name, role, department);
        return new AppPrincipal(user.getId(), name, role, department, true, user.getSecretHash(), T0);
    }

    private void changeUser(AppPrincipal principal, String assignment) {
        jdbc.update("UPDATE user SET " + assignment + " WHERE id = ?", principal.id());
        entities.clear();
    }

    @Test
    void deliver_reachesEverySubscriberOnce() {
        var a = hub.subscribe(principal("user.a", Role.WAITER, null), new Recorder());
        var b = hub.subscribe(principal("user.b", Role.CASHIER, null), new Recorder());

        hub.deliver(new ChangeEvent(Kind.TABLES, null));

        assertThat(((Recorder) a).changes()).isEqualTo(1);
        assertThat(((Recorder) b).changes()).isEqualTo(1);
        assertThat(((Recorder) a).sent).anyMatch(s -> s.contains("{\"kind\":\"TABLES\"}"));
    }

    @Test
    void deliver_stationGetsOnlyTicketsOfItsDepartment() {
        var kitchen = (Recorder) hub.subscribe(principal("user.k", Role.STATION, Department.KITCHEN), new Recorder());

        hub.deliver(new ChangeEvent(Kind.TICKETS, Department.BAR));
        hub.deliver(new ChangeEvent(Kind.TABLES, null));
        assertThat(kitchen.changes()).isZero();

        hub.deliver(new ChangeEvent(Kind.TICKETS, Department.KITCHEN));
        assertThat(kitchen.changes()).isEqualTo(1);
        assertThat(kitchen.sent).anyMatch(s -> s.contains("{\"kind\":\"TICKETS\",\"department\":\"KITCHEN\"}"));
    }

    @Test
    void heartbeat_closesDisabledUser() {
        var principal = principal("user.d", Role.WAITER, null);
        var emitter = (Recorder) hub.subscribe(principal, new Recorder());
        changeUser(principal, "active = FALSE");

        hub.heartbeat();

        assertThat(emitter.completed).isTrue();
        assertThat(hub.subscriberCount()).isZero();
    }

    @Test
    void heartbeat_closesChangedSecret() {
        var principal = principal("user.s", Role.WAITER, null);
        var emitter = (Recorder) hub.subscribe(principal, new Recorder());
        changeUser(principal, "secret_hash = 'another-hash'");

        hub.heartbeat();

        assertThat(emitter.completed).isTrue();
    }

    @Test
    void heartbeat_closesAfterTwelveHours() {
        var emitter = (Recorder) hub.subscribe(principal("user.t", Role.WAITER, null), new Recorder());
        when(clock.instant()).thenReturn(T0.plus(Duration.ofHours(12)));

        hub.heartbeat();

        assertThat(emitter.completed).isTrue();
        assertThat(hub.subscriberCount()).isZero();
    }

    @Test
    void heartbeat_keepsValidUserAndPings() {
        var emitter = (Recorder) hub.subscribe(principal("user.v", Role.WAITER, null), new Recorder());
        long before = emitter.pings();

        hub.heartbeat();

        assertThat(emitter.completed).isFalse();
        assertThat(emitter.pings()).isEqualTo(before + 1);
        assertThat(hub.subscriberCount()).isEqualTo(1);
    }

    @Test
    void subscribe_sixthStreamOfOneUserClosesTheOldest() {
        var principal = principal("user.m", Role.WAITER, null);
        var streams = new ArrayList<Recorder>();
        for (int i = 0; i < 6; i++) {
            streams.add((Recorder) hub.subscribe(principal, new Recorder()));
        }

        assertThat(streams.get(0).completed).isTrue();
        assertThat(streams.subList(1, 6)).noneMatch(s -> s.completed);
        assertThat(hub.subscriberCount()).isEqualTo(5);
    }
}
