package it.codewithfil.festpro;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseMigrationTest {

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void appliesBaselineMigration() {
        assertThat(flyway.info().current()).isNotNull();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("1");
    }

    @Test
    @Transactional
    void storesAccentsAndEuroSign() {
        jdbc.execute("CREATE TEMPORARY TABLE charset_probe (value VARCHAR(50))");
        jdbc.update("INSERT INTO charset_probe VALUES (?)", "Caffè e tiramisù 2 €");
        assertThat(jdbc.queryForObject("SELECT value FROM charset_probe", String.class))
                .isEqualTo("Caffè e tiramisù 2 €");
    }
}
