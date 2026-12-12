package it.codewithfil.festpro.tables;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.festival.FestivalInput;
import it.codewithfil.festpro.festival.FestivalService;
import it.codewithfil.festpro.festival.PaperFormat;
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
class TableConcurrencyTest {

    @Autowired
    FestivalService festivals;

    @Autowired
    TableService tables;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void bulk_concurrentSameRange_oneWins() throws Exception {
        clean();
        try {
            var festival = festivals.create(new FestivalInput("Gara", LocalDate.of(2027, 8, 1),
                    LocalDate.of(2027, 8, 2), 0, "", PaperFormat.ROLL_80, null, null, null)).getId();
            var area = tables.createArea(festival, "Sala").getId();
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(4)) {
                var results = java.util.stream.IntStream.range(0, 4).mapToObj(i -> pool.submit(() -> {
                    start.await();
                    try {
                        tables.createRange(festival, 1, 50, area, 4);
                        return true;
                    } catch (RuntimeException lost) {
                        return false;
                    }
                })).toList();
                start.countDown();
                long winners = 0;
                for (var result : results) {
                    winners += result.get() ? 1 : 0;
                }

                assertThat(winners).isEqualTo(1);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM dining_table", Integer.class)).isEqualTo(50);
            }
        } finally {
            clean();
        }
    }

    private void clean() {
        jdbc.update("DELETE FROM dining_table");
        jdbc.update("DELETE FROM area");
        jdbc.update("DELETE FROM festival");
    }
}
