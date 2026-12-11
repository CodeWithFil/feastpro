package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Not transactional on purpose: the unique key of the database is what is being tested. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserConcurrencyTest {

    @Autowired
    UserService service;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void create_concurrentSameName_oneWins() throws Exception {
        var name = "gara" + UUID.randomUUID().toString().substring(0, 8);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(8)) {
            var results = java.util.stream.IntStream.range(0, 8).mapToObj(i -> pool.submit(() -> {
                start.await();
                try {
                    service.create(name, "123456", Role.WAITER, null);
                    return true;
                } catch (DuplicateUsernameException e) {
                    return false;
                }
            })).toList();
            start.countDown();
            long winners = 0;
            for (var result : results) {
                winners += result.get() ? 1 : 0;
            }

            assertThat(winners).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user WHERE username = ?", Integer.class, name))
                    .isEqualTo(1);
        } finally {
            jdbc.update("DELETE FROM user WHERE username = ?", name);
        }
    }
}
