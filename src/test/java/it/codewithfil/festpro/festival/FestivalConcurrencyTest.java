package it.codewithfil.festpro.festival;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import java.time.LocalDate;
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
class FestivalConcurrencyTest {

    @Autowired
    FestivalService service;

    @Autowired
    JdbcTemplate jdbc;

    private FestivalInput input(String name) {
        return new FestivalInput(name, LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 5), 0, "",
                PaperFormat.ROLL_80, null, null, null);
    }

    @Test
    void activate_concurrently_leavesOneActive() throws Exception {
        jdbc.update("DELETE FROM festival");
        try {
            var a = service.create(input("A")).getId();
            var b = service.create(input("B")).getId();
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var tasks = java.util.List.of(a, b).stream().map(id -> pool.submit(() -> {
                    start.await();
                    try {
                        service.activate(1L, id);
                    } catch (RuntimeException expected) {
                        // one of the two may lose the race
                    }
                    return null;
                })).toList();
                start.countDown();
                for (var task : tasks) {
                    task.get();
                }
            }

            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM festival WHERE active", Integer.class))
                    .isEqualTo(1);
        } finally {
            jdbc.update("DELETE FROM festival");
        }
    }
}
