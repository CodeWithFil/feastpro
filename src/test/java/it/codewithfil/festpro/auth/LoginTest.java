package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditEntry;
import it.codewithfil.festpro.audit.AuditRepository;
import it.codewithfil.festpro.stations.Department;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LoginTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    @Autowired
    UserRepository users;

    @Autowired
    AuditRepository audit;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    jakarta.persistence.EntityManager entities;

    @BeforeEach
    void createUsers() {
        service.create("mario", "123456", Role.WAITER, null);
        service.create("anna", "password-cassa", Role.CASHIER, null);
        service.create("cucina", "password-cucina", Role.STATION, Department.KITCHEN);
        service.create("capo", "password-capo", Role.ADMIN, null);
    }

    private MockHttpSession login(String username, String secret) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(secret))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void login_waiterWithPin_succeeds() throws Exception {
        var session = login("mario", "123456");

        mvc.perform(get("/api/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("mario"))
                .andExpect(jsonPath("$.role").value("WAITER"));
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/waiter"));
    }

    @Test
    void login_isCaseInsensitiveOnUsername() throws Exception {
        login(" MARIO ", "123456");
    }

    @Test
    void login_wrongSecretUnknownUserAndDisabledUser_giveSameResponse() throws Exception {
        jdbc.update("UPDATE user SET active = FALSE WHERE username = 'anna'");
        // The test shares one persistence context with the request: drop the stale entity.
        entities.clear();

        mvc.perform(formLogin().user("mario").password("000000")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin().user("nessuno").password("000000")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin().user("anna").password("password-cassa")).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void login_withoutCsrf_returns403() throws Exception {
        mvc.perform(post("/login").param("username", "mario").param("password", "123456"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPathAsCashier_returns403() throws Exception {
        var session = login("anna", "password-cassa");

        mvc.perform(get("/api/admin/users").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void stationCannotReachWaiterPath() throws Exception {
        var session = login("cucina", "password-cucina");

        mvc.perform(get("/api/me").session(session)).andExpect(jsonPath("$.department").value("KITCHEN"));
        mvc.perform(get("/api/tables").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void adminIncludesWaiter() throws Exception {
        var session = login("capo", "password-capo");

        // Authorized: the request reaches the service, which answers 409 because no festival is active.
        mvc.perform(get("/api/tables").session(session)).andExpect(status().isConflict());
    }

    @Test
    void logout_endsSession() throws Exception {
        var session = login("mario", "123456");

        mvc.perform(logout()).andExpect(redirectedUrl("/login?logout"));
        mvc.perform(post("/logout").session(session)
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(redirectedUrl("/login?logout"));
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void login_recordsSuccessAndFailure() throws Exception {
        audit.deleteAll();

        mvc.perform(formLogin().user("mario").password("999999"));
        login("mario", "123456");

        assertThat(audit.findAll()).extracting(AuditEntry::getAction)
                .containsExactlyInAnyOrder(AuditAction.LOGIN_FAILURE, AuditAction.LOGIN_SUCCESS);
        assertThat(audit.findAll()).extracting(AuditEntry::getDetails)
                .allSatisfy(details -> assertThat(details).isEqualTo("mario"));
    }
}
