package it.codewithfil.festpro.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import it.codewithfil.festpro.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Behind the hosted proxy every request comes from the proxy; the forwarded address keeps devices apart. */
@SpringBootTest(properties = "server.forward-headers-strategy=framework")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ForwardedClientThrottleTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    private void attempt(String forwardedFor, String pin, String target) throws Exception {
        mvc.perform(post("/login").with(csrf()).header("X-Forwarded-For", forwardedFor)
                .param("username", "giulia").param("password", pin)).andExpect(redirectedUrl(target));
    }

    @Test
    void wrongPinsFromOneDevice_doNotSlowDownAnother() throws Exception {
        service.create("giulia", "123456", Role.WAITER, null);
        for (int i = 0; i < 5; i++) {
            attempt("203.0.113.5", "000000", "/login?error");
        }

        attempt("203.0.113.5", "123456", "/login?wait");
        attempt("203.0.113.9", "123456", "/");
    }
}
