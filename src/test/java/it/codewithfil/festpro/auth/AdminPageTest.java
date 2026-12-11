package it.codewithfil.festpro.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.codewithfil.festpro.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminPageTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    @BeforeEach
    void createUsers() {
        service.create("capo", "password-capo", Role.ADMIN, null);
        service.create("anna", "password-cassa", Role.CASHIER, null);
    }

    private MockHttpSession login(String username, String secret) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(secret))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void adminPage_asAdmin_ok() throws Exception {
        var session = login("capo", "password-capo");

        mvc.perform(get("/admin/users").session(session)).andExpect(status().isOk());
        mvc.perform(get("/js/users.js").session(session)).andExpect(status().isOk());
        mvc.perform(get("/").session(session)).andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/users")));
    }

    @Test
    void adminPage_asCashier_returns403() throws Exception {
        var session = login("anna", "password-cassa");

        mvc.perform(get("/admin/users").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/admin/users"))));
    }

    @Test
    void adminPage_anonymous_redirects() throws Exception {
        mvc.perform(get("/admin/users")).andExpect(redirectedUrl("/login"));
    }
}
