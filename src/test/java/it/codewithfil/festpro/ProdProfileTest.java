package it.codewithfil.festpro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** The production profile is read like Spring does, with environment variables standing in for the real ones. */
class ProdProfileTest {

    private static StandardEnvironment environment(Map<String, Object> variables) throws IOException {
        var env = new StandardEnvironment();
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addLast(new MapPropertySource("variables", variables));
        for (var source : new YamlPropertySourceLoader().load("prod", new ClassPathResource("application-prod.yaml"))) {
            env.getPropertySources().addLast(source);
        }
        return env;
    }

    private static final Map<String, Object> FULL = Map.of("FESTPRO_SSL_KEYSTORE", "certs/festpro.p12",
            "FESTPRO_SSL_KEYSTORE_PASSWORD", "secret-for-test", "FESTPRO_DB_PASSWORD", "db-pass");

    @Test
    void ssl_isEnabledFromEnvironment() throws Exception {
        var env = environment(FULL);

        assertThat(env.getProperty("server.ssl.enabled", Boolean.class)).isTrue();
        assertThat(env.getProperty("server.ssl.key-store")).isEqualTo("file:certs/festpro.p12");
        assertThat(env.getProperty("server.ssl.key-store-type")).isEqualTo("PKCS12");
        assertThat(env.getProperty("server.ssl.key-store-password")).isEqualTo("secret-for-test");
    }

    @Test
    void port_defaultsTo443_andFollowsEnvironment() throws Exception {
        assertThat(environment(FULL).getProperty("server.port")).isEqualTo("443");
        var custom = new java.util.HashMap<>(FULL);
        custom.put("FESTPRO_PORT", "8443");
        assertThat(environment(custom).getProperty("server.port")).isEqualTo("8443");
    }

    @Test
    void sessionCookie_isSecure() throws Exception {
        assertThat(environment(FULL).getProperty("server.servlet.session.cookie.secure", Boolean.class)).isTrue();
    }

    @Test
    void logFile_rotates() throws Exception {
        var env = environment(FULL);

        assertThat(env.getProperty("logging.file.name")).isEqualTo("logs/festpro.log");
        assertThat(env.getProperty("logging.logback.rollingpolicy.max-file-size")).isEqualTo("10MB");
        assertThat(env.getProperty("logging.logback.rollingpolicy.max-history")).isEqualTo("14");
        assertThat(env.getProperty("logging.logback.rollingpolicy.total-size-cap")).isEqualTo("1GB");
    }

    @Test
    void database_comesFromTheEnvironment() throws Exception {
        var env = environment(Map.of("FESTPRO_SSL_KEYSTORE", "k.p12", "FESTPRO_SSL_KEYSTORE_PASSWORD", "x",
                "FESTPRO_DB_PASSWORD", "db-pass", "FESTPRO_DB_PORT", "3307"));

        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("db-pass");
        assertThat(env.getProperty("spring.datasource.url")).contains(":3307/festpro");
    }

    @Test
    void withoutKeystoreVariable_resolutionFails() throws Exception {
        var env = environment(Map.of("FESTPRO_SSL_KEYSTORE_PASSWORD", "x", "FESTPRO_DB_PASSWORD", "db"));

        assertThatThrownBy(() -> env.getProperty("server.ssl.key-store")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FESTPRO_SSL_KEYSTORE");
    }

    @Test
    void withoutKeystorePassword_resolutionFails() throws Exception {
        var env = environment(Map.of("FESTPRO_SSL_KEYSTORE", "k.p12", "FESTPRO_DB_PASSWORD", "db"));

        assertThatThrownBy(() -> env.getProperty("server.ssl.key-store-password"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("FESTPRO_SSL_KEYSTORE_PASSWORD");
    }
}
