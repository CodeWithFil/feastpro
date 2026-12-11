package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class PasswordChangeTest {

    private static final String OLD = "password-iniziale";

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    @Autowired
    UserRepository users;

    @Autowired
    PasswordEncoder encoder;

    private MockHttpSession session;

    @BeforeEach
    void logInAsNewAdmin() throws Exception {
        service.create("nuovo", OLD, Role.ADMIN, null).requirePasswordChange();
        session = login("nuovo", OLD);
    }

    private MockHttpSession login(String username, String secret) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(secret))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    private ResultActions change(MockHttpSession as, String current, String next) throws Exception {
        return mvc.perform(post("/api/me/password").session(as).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next)));
    }

    @Test
    void pendingChange_apiReturns403() throws Exception {
        mvc.perform(get("/api/me").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void pendingChange_pageRedirects() throws Exception {
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/change-password"));
        mvc.perform(get("/change-password").session(session)).andExpect(status().isOk());
        mvc.perform(get("/js/api.js").session(session)).andExpect(status().isOk());
    }

    @Test
    void change_withWrongCurrent_rejected() throws Exception {
        change(session, "sbagliata-di-certo", "password-nuova").andExpect(status().isBadRequest());
    }

    @Test
    void change_toSamePassword_rejected() throws Exception {
        change(session, OLD, OLD).andExpect(status().isBadRequest());
    }

    @Test
    void change_tooShort_rejected() throws Exception {
        change(session, OLD, "corta").andExpect(status().isBadRequest());
    }

    @Test
    void change_clearsFlagAndEndsSession() throws Exception {
        change(session, OLD, "password-nuova").andExpect(status().isNoContent());

        var user = users.findByUsername("nuovo").orElseThrow();
        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(encoder.matches("password-nuova", user.getSecretHash())).isTrue();
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/me").session(login("nuovo", "password-nuova"))).andExpect(status().isOk());
    }

    @Test
    void change_asWaiter_returns403() throws Exception {
        service.create("mario", "123456", Role.WAITER, null);

        change(login("mario", "123456"), "123456", "password-nuova").andExpect(status().isForbidden());
    }

    @Test
    void change_anonymous_returns401() throws Exception {
        change(new MockHttpSession(), OLD, "password-nuova").andExpect(status().isUnauthorized());
    }
}
