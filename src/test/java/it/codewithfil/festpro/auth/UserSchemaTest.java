package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import it.codewithfil.festpro.TestcontainersConfiguration;
import it.codewithfil.festpro.stations.Department;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class UserSchemaTest {

    @Autowired
    UserService service;

    @Test
    void create_waiterWithFiveDigitPin_rejected() {
        assertThatThrownBy(() -> service.create("mario", "12345", Role.WAITER, null))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void create_cashierWithSevenCharPassword_rejected() {
        assertThatThrownBy(() -> service.create("anna", "sette77", Role.CASHIER, null))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void create_passwordOver72Bytes_rejected() {
        assertThatThrownBy(() -> service.create("anna", "à".repeat(37), Role.CASHIER, null))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void create_stationWithoutDepartment_rejected() {
        assertThatThrownBy(() -> service.create("cucina", "password-prova", Role.STATION, null))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void create_departmentOutsideStation_rejected() {
        assertThatThrownBy(() -> service.create("anna", "password-prova", Role.CASHIER, Department.BAR))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void create_invalidUsername_rejected() {
        assertThatThrownBy(() -> service.create("ma rio", "123456", Role.WAITER, null))
                .isInstanceOf(InvalidUserException.class);
    }

    @Test
    void create_storesBcryptHashAndLowercaseName() {
        var user = service.create(" Mario ", "123456", Role.WAITER, null);

        assertThat(user.getUsername()).isEqualTo("mario");
        assertThat(user.getSecretHash()).startsWith("$2").doesNotContain("123456");
        assertThat(user.isActive()).isTrue();
        assertThat(user.isMustChangePassword()).isFalse();
    }

    @Test
    void create_duplicateName_rejected() {
        service.create("mario", "123456", Role.WAITER, null);

        assertThatThrownBy(() -> service.create("MARIO", "654321", Role.WAITER, null))
                .isInstanceOf(DuplicateUsernameException.class);
    }
}
