package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import it.codewithfil.festpro.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminBootstrapTest {

    @Autowired
    UserService service;

    @Autowired
    UserRepository users;

    @BeforeEach
    void emptyTable() {
        users.deleteAll();
        users.flush();
    }

    private AdminBootstrap bootstrap(String username, String password) {
        return new AdminBootstrap(users, service, username, password);
    }

    @Test
    void bootstrap_whenNoAdmin_createsAdminThatMustChangePassword() {
        bootstrap("capo", "password-prova").run();

        var admin = users.findByUsername("capo").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isMustChangePassword()).isTrue();
    }

    @Test
    void bootstrap_whenAdminExists_changesNothing() {
        service.create("capo", "password-prova", Role.ADMIN, null);

        bootstrap("altro", "password-prova").run();

        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void bootstrap_withoutVariables_createsNothing() {
        bootstrap("", "").run();

        assertThat(users.count()).isZero();
    }

    @Test
    void bootstrap_withShortPassword_fails() {
        assertThatThrownBy(() -> bootstrap("capo", "corta").run())
                .isInstanceOf(InvalidUserException.class);
    }
}
