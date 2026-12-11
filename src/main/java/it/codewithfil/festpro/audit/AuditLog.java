package it.codewithfil.festpro.audit;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records who did what. Callers must never pass a PIN or password in the details. */
@Service
public class AuditLog {

    private static final int MAX_DETAILS = 255;

    private final AuditRepository entries;
    private final Clock clock;

    AuditLog(AuditRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    @Transactional
    public void record(AuditAction action, Long userId, String details) {
        var text = details == null ? "" : details;
        if (text.length() > MAX_DETAILS) {
            text = text.substring(0, MAX_DETAILS);
        }
        entries.save(new AuditEntry(userId, action, text, clock.instant()));
    }
}
