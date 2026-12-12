package it.codewithfil.festpro.festival;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

class ConfigExceptionHandlerTest {

    @Test
    void databaseRefusal_becomes409() {
        var problem = new ConfigExceptionHandler().integrity(new DataIntegrityViolationException("FK"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getDetail()).doesNotContain("FK");
    }
}
