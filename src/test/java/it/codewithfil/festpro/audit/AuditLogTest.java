package it.codewithfil.festpro.audit;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuditLogTest {

    @Autowired
    AuditLog audit;

    @Autowired
    AuditRepository entries;

    @Test
    void record_storesActionUserAndUtcTime() {
        entries.deleteAll();

        audit.record(AuditAction.LOGIN_FAILURE, null, "mario");

        var entry = entries.findAll().getFirst();
        assertThat(entry.getAction()).isEqualTo(AuditAction.LOGIN_FAILURE);
        assertThat(entry.getUserId()).isNull();
        assertThat(entry.getDetails()).isEqualTo("mario");
        assertThat(Duration.between(entry.getCreatedAt(), Instant.now()).abs()).isLessThan(Duration.ofMinutes(1));
    }

    @Test
    void record_truncatesDetailsTo255() {
        entries.deleteAll();

        audit.record(AuditAction.LOGIN_FAILURE, null, "x".repeat(300));

        assertThat(entries.findAll().getFirst().getDetails()).hasSize(255);
    }
}
