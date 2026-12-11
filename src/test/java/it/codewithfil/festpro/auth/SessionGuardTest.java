package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class SessionGuardTest {

    private static final Instant LOGIN = Instant.parse("2027-08-01T10:00:00Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entities;

    @MockitoBean
    Clock clock;

    private MockHttpSession session;

    @BeforeEach
    void logIn() throws Exception {
        when(clock.instant()).thenReturn(LOGIN);
        service.create("mario", "123456", Role.WAITER, null);
        session = (MockHttpSession) mvc.perform(formLogin().user("mario").password("123456"))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    private void changeUser(String assignment) {
        jdbc.update("UPDATE user SET " + assignment + " WHERE username = 'mario'");
        entities.clear();
    }

    @Test
    void session_after11h59m_stillValid() throws Exception {
        when(clock.instant()).thenReturn(LOGIN.plus(Duration.ofHours(12)).minusSeconds(60));

        mvc.perform(get("/api/me").session(session)).andExpect(status().isOk());
    }

    @Test
    void session_after12h_rejected() throws Exception {
        when(clock.instant()).thenReturn(LOGIN.plus(Duration.ofHours(12)));

        mvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void disabledUser_nextRequestRejected() throws Exception {
        changeUser("active = FALSE");

        mvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void secretReset_nextRequestRejected() throws Exception {
        changeUser("secret_hash = 'changed'");

        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/login"));
        assertThat(session.isInvalid()).isTrue();
    }
}
