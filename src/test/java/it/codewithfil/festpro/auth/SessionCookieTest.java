package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class SessionCookieTest {

    @LocalServerPort
    int port;

    @Test
    void sessionCookie_isHttpOnlyStrictSecure() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/login")).build();

        try (var client = HttpClient.newHttpClient()) {
            var cookie = client.send(request, HttpResponse.BodyHandlers.discarding())
                    .headers().firstValue("Set-Cookie").orElseThrow();

            assertThat(cookie).startsWith("JSESSIONID=")
                    .contains("HttpOnly").contains("Secure").contains("SameSite=Strict");
        }
    }
}
