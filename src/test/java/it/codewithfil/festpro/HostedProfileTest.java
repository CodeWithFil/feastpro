package it.codewithfil.festpro;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** The hosted profile: one instance per festival behind a reverse proxy that holds the certificate. */
class HostedProfileTest {

    private static StandardEnvironment environment(Map<String, Object> variables) throws IOException {
        var env = new StandardEnvironment();
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addLast(new MapPropertySource("variables", variables));
        for (var source : new YamlPropertySourceLoader().load("hosted", new ClassPathResource("application-hosted.yaml"))) {
            env.getPropertySources().addLast(source);
        }
        return env;
    }

    private static final Map<String, Object> MINIMAL = Map.of("FESTPRO_DB_PASSWORD", "db-pass");

    @Test
    void tls_isLeftToTheProxy() throws Exception {
        var env = environment(MINIMAL);

        assertThat(env.getProperty("server.ssl.enabled", Boolean.class, false)).isFalse();
        assertThat(env.getProperty("server.port")).isEqualTo("8080");
    }

    @Test
    void forwardedHeaders_areTrusted_soEachDeviceKeepsItsOwnLoginCount() throws Exception {
        assertThat(environment(MINIMAL).getProperty("server.forward-headers-strategy")).isEqualTo("framework");
    }

    @Test
    void sessionCookie_staysSecure() throws Exception {
        assertThat(environment(MINIMAL).getProperty("server.servlet.session.cookie.secure", Boolean.class)).isTrue();
    }

    @Test
    void database_hostDefaultsToTheComposeServiceAndFollowsEnvironment() throws Exception {
        assertThat(environment(MINIMAL).getProperty("spring.datasource.url")).contains("//db:3306/festpro");
        var custom = Map.<String, Object>of("FESTPRO_DB_PASSWORD", "x", "FESTPRO_DB_HOST", "mysql.internal",
                "FESTPRO_DB_PORT", "3310");
        assertThat(environment(custom).getProperty("spring.datasource.url")).contains("//mysql.internal:3310/festpro");
    }

    @Test
    void logs_goToTheConsoleOnly() throws Exception {
        assertThat(environment(MINIMAL).getProperty("logging.file.name")).isNull();
    }
}
