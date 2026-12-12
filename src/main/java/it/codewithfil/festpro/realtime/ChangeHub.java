package it.codewithfil.festpro.realtime;

import it.codewithfil.festpro.auth.AppPrincipal;
import it.codewithfil.festpro.auth.Role;
import it.codewithfil.festpro.auth.SessionRules;
import it.codewithfil.festpro.auth.UserRepository;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Keeps the open event streams and tells them when something changed. Events go out after the commit,
 * so a client that reads again always finds the new data. Every few seconds the hub also checks that
 * each stream still belongs to a valid session, and closes the ones that do not.
 */
@Component
public class ChangeHub {

    static final int MAX_STREAMS_PER_USER = 5;

    private record Subscriber(AppPrincipal principal, SseEmitter emitter) {
    }

    private final List<Subscriber> subscribers = new CopyOnWriteArrayList<>();
    private final ExecutorService sender = Executors.newSingleThreadExecutor(runnable -> {
        var thread = new Thread(runnable, "change-hub");
        thread.setDaemon(true);
        return thread;
    });
    private final UserRepository users;
    private final Clock clock;

    ChangeHub(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    SseEmitter subscribe(AppPrincipal principal) {
        return subscribe(principal, new SseEmitter(0L));
    }

    /** The emitter is a parameter so tests can watch what is sent. */
    SseEmitter subscribe(AppPrincipal principal, SseEmitter emitter) {
        var own = subscribers.stream().filter(s -> s.principal().id() == principal.id()).toList();
        for (int i = 0; i <= own.size() - MAX_STREAMS_PER_USER; i++) {
            close(own.get(i));
        }
        var subscriber = new Subscriber(principal, emitter);
        subscribers.add(subscriber);
        emitter.onCompletion(() -> subscribers.remove(subscriber));
        emitter.onTimeout(() -> subscribers.remove(subscriber));
        emitter.onError(error -> subscribers.remove(subscriber));
        try {
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(subscriber);
        }
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void onChange(ChangeEvent event) {
        sender.execute(() -> deliver(event));
    }

    /** Sends the event now. Stations only hear about the tickets of their own department. */
    void deliver(ChangeEvent event) {
        for (var subscriber : subscribers) {
            if (hears(subscriber.principal(), event)) {
                send(subscriber, SseEmitter.event().name("changed").data(event.json()));
            }
        }
    }

    private static boolean hears(AppPrincipal principal, ChangeEvent event) {
        if (principal.role() != Role.STATION) {
            return true;
        }
        return event.kind() == ChangeEvent.Kind.TICKETS && event.department() == principal.department();
    }

    @Scheduled(fixedDelayString = "${festpro.stream.heartbeat-ms:15000}")
    void heartbeat() {
        var now = clock.instant();
        for (var subscriber : subscribers) {
            var principal = subscriber.principal();
            var valid = users.findById(principal.id()).filter(user -> SessionRules.isValid(principal, user, now));
            if (valid.isEmpty()) {
                close(subscriber);
            } else {
                send(subscriber, SseEmitter.event().comment("ping"));
            }
        }
    }

    private void send(Subscriber subscriber, SseEmitter.SseEventBuilder event) {
        try {
            subscriber.emitter().send(event);
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(subscriber);
        }
    }

    private void close(Subscriber subscriber) {
        subscribers.remove(subscriber);
        subscriber.emitter().complete();
    }

    int subscriberCount() {
        return subscribers.size();
    }

    /** Drops every stream. Used by tests that share this singleton. */
    void reset() {
        subscribers.clear();
    }

    @PreDestroy
    void stop() {
        sender.shutdownNow();
    }
}
