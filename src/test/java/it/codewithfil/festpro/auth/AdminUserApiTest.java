package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditEntry;
import it.codewithfil.festpro.audit.AuditRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminUserApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    @Autowired
    UserRepository users;

    @Autowired
    AuditRepository audit;

    private User admin;
    private User waiter;
    private MockHttpSession adminSession;
    private MockHttpSession cashierSession;

    @BeforeEach
    void setUp() throws Exception {
        admin = service.create("capo", "password-capo", Role.ADMIN, null);
        waiter = service.create("mario", "123456", Role.WAITER, null);
        service.create("anna", "password-cassa", Role.CASHIER, null);
        adminSession = login("capo", "password-capo");
        cashierSession = login("anna", "password-cassa");
        audit.deleteAll();
    }

    private MockHttpSession login(String username, String secret) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(secret))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session, String json)
            throws Exception {
        var builder = request.with(csrf()).contentType(MediaType.APPLICATION_JSON);
        if (json != null) {
            builder.content(json);
        }
        return mvc.perform(session == null ? builder : builder.session(session));
    }

    private static final String NEW_WAITER = "{\"username\":\"luca\",\"secret\":\"654321\",\"role\":\"WAITER\"}";

    @Test
    void list_asCashier_returns403() throws Exception {
        mvc.perform(get("/api/admin/users").session(cashierSession)).andExpect(status().isForbidden());
    }

    @Test
    void list_anonymous_returns401() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void create_asCashier_returns403() throws Exception {
        send(post("/api/admin/users"), cashierSession, NEW_WAITER).andExpect(status().isForbidden());
        assertThat(users.existsByUsername("luca")).isFalse();
    }

    @Test
    void create_anonymous_returns401() throws Exception {
        send(post("/api/admin/users"), null, NEW_WAITER).andExpect(status().isUnauthorized());
    }

    @Test
    void setActive_asCashier_returns403() throws Exception {
        send(put("/api/admin/users/" + waiter.getId() + "/active"), cashierSession, "{\"active\":false}")
                .andExpect(status().isForbidden());
        assertThat(users.findById(waiter.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void setActive_anonymous_returns401() throws Exception {
        send(put("/api/admin/users/" + waiter.getId() + "/active"), null, "{\"active\":false}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void resetSecret_asCashier_returns403() throws Exception {
        send(put("/api/admin/users/" + waiter.getId() + "/secret"), cashierSession, "{\"secret\":\"111111\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void resetSecret_anonymous_returns401() throws Exception {
        send(put("/api/admin/users/" + waiter.getId() + "/secret"), null, "{\"secret\":\"111111\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_thenList_showsNewUser() throws Exception {
        send(post("/api/admin/users"), adminSession, NEW_WAITER).andExpect(status().isCreated());

        mvc.perform(get("/api/admin/users").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='luca')].role").value("WAITER"))
                .andExpect(jsonPath("$[?(@.username=='luca')].active").value(true));
    }

    @Test
    void create_duplicateName_returns409() throws Exception {
        send(post("/api/admin/users"), adminSession,
                "{\"username\":\"MARIO\",\"secret\":\"654321\",\"role\":\"WAITER\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void create_invalidInput_returns400() throws Exception {
        send(post("/api/admin/users"), adminSession,
                "{\"username\":\"luca\",\"secret\":\"123\",\"role\":\"WAITER\"}")
                .andExpect(status().isBadRequest());
        send(post("/api/admin/users"), adminSession,
                "{\"username\":\"cucina\",\"secret\":\"password-cucina\",\"role\":\"STATION\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void disableSelf_returns409() throws Exception {
        send(put("/api/admin/users/" + admin.getId() + "/active"), adminSession, "{\"active\":false}")
                .andExpect(status().isConflict());
        assertThat(users.findById(admin.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void unknownUser_returns404() throws Exception {
        send(put("/api/admin/users/999999/active"), adminSession, "{\"active\":false}")
                .andExpect(status().isNotFound());
    }

    @Test
    void disable_endsTheTargetSession_andEnableLetsThemBackIn() throws Exception {
        var waiterSession = login("mario", "123456");

        send(put("/api/admin/users/" + waiter.getId() + "/active"), adminSession, "{\"active\":false}")
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").session(waiterSession)).andExpect(status().isUnauthorized());
        mvc.perform(formLogin().user("mario").password("123456")).andExpect(redirectedUrl("/login?error"));

        send(put("/api/admin/users/" + waiter.getId() + "/active"), adminSession, "{\"active\":true}")
                .andExpect(status().isNoContent());
        login("mario", "123456");
    }

    @Test
    void reset_appliesRulesOfUserRole() throws Exception {
        var cashier = users.findByUsername("anna").orElseThrow();

        send(put("/api/admin/users/" + waiter.getId() + "/secret"), adminSession, "{\"secret\":\"password-lunga\"}")
                .andExpect(status().isBadRequest());
        send(put("/api/admin/users/" + cashier.getId() + "/secret"), adminSession, "{\"secret\":\"123456\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void reset_changesSecretAndEndsTheTargetSession() throws Exception {
        var waiterSession = login("mario", "123456");

        send(put("/api/admin/users/" + waiter.getId() + "/secret"), adminSession, "{\"secret\":\"111111\"}")
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/me").session(waiterSession)).andExpect(status().isUnauthorized());
        login("mario", "111111");
    }

    @Test
    void responses_neverContainSecretHash() throws Exception {
        mvc.perform(get("/api/admin/users").session(adminSession))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("$2"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret"))));
    }

    @Test
    void changes_areAudited() throws Exception {
        send(post("/api/admin/users"), adminSession, NEW_WAITER);
        send(put("/api/admin/users/" + waiter.getId() + "/active"), adminSession, "{\"active\":false}");
        send(put("/api/admin/users/" + waiter.getId() + "/active"), adminSession, "{\"active\":true}");
        send(put("/api/admin/users/" + waiter.getId() + "/secret"), adminSession, "{\"secret\":\"111111\"}");

        assertThat(audit.findAll()).extracting(AuditEntry::getAction)
                .containsExactly(AuditAction.USER_CREATED, AuditAction.USER_DISABLED, AuditAction.USER_ENABLED,
                        AuditAction.SECRET_RESET);
        assertThat(audit.findAll()).extracting(AuditEntry::getUserId).containsOnly(admin.getId());
        assertThat(audit.findAll()).extracting(AuditEntry::getDetails).noneMatch(d -> d.contains("111111"));
    }
}
