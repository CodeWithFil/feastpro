package it.codewithfil.festpro.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import it.codewithfil.festpro.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LoginThrottleWebTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserService service;

    private void expect(String username, String pin, String target) throws Exception {
        mvc.perform(formLogin().user(username).password(pin)).andExpect(redirectedUrl(target));
    }

    @Test
    void web_correctPinTooEarly_rejected() throws Exception {
        service.create("lucia", "123456", Role.WAITER, null);
        for (int i = 0; i < 5; i++) {
            expect("lucia", "000000", "/login?error");
        }

        expect("lucia", "123456", "/login?wait");
    }

    @Test
    void web_usernameVariantsShareCount() throws Exception {
        for (String name : new String[] {"piero", "Piero", "PIERO", " piero", "piero "}) {
            expect(name, "000000", "/login?error");
        }

        expect("pIeRo", "000000", "/login?wait");
    }
}
