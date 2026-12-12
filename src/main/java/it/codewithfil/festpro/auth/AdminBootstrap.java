package it.codewithfil.festpro.auth;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first administrator from the environment, only while none exists. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final UserService service;
    private final String username;
    private final String password;

    AdminBootstrap(UserRepository users, UserService service,
            @Value("${FESTPRO_ADMIN_USERNAME:}") String username,
            @Value("${FESTPRO_ADMIN_PASSWORD:}") String password) {
        this.users = users;
        this.service = service;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(@NonNull ApplicationArguments args) {
        run();
    }

    void run() {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            log.warn("Nessun amministratore: imposta FESTPRO_ADMIN_USERNAME e FESTPRO_ADMIN_PASSWORD e riavvia.");
            return;
        }
        service.create(username, password, Role.ADMIN, null).requirePasswordChange();
        log.info("Primo amministratore creato.");
    }
}
