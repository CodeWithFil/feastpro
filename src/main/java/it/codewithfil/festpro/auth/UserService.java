package it.codewithfil.festpro.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,32}");
    private static final Pattern PIN = Pattern.compile("[0-9]{6}");

    private final UserRepository users;
    private final PasswordEncoder encoder;

    UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    public User create(String username, String secret, Role role, Department department) {
        var name = normalize(username);
        if (!USERNAME.matcher(name).matches()) {
            throw new InvalidUserException(
                    "Il nome utente va da 3 a 32 caratteri: lettere, cifre, punto, trattino o trattino basso.");
        }
        if (role == null) {
            throw new InvalidUserException("Scegli un ruolo.");
        }
        if ((role == Role.STATION) != (department != null)) {
            throw new InvalidUserException("Il reparto serve alle postazioni, e solo a loro.");
        }
        checkSecret(role, secret);
        if (users.existsByUsername(name)) {
            throw new DuplicateUsernameException();
        }
        try {
            return users.saveAndFlush(new User(name, encoder.encode(secret), role, department));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateUsernameException();
        }
    }

    void checkSecret(Role role, String secret) {
        if (secret == null) {
            throw new InvalidUserException("Manca il PIN o la password.");
        }
        if (role == Role.WAITER) {
            if (!PIN.matcher(secret).matches()) {
                throw new InvalidUserException("Il PIN del cameriere è di 6 cifre.");
            }
        } else if (secret.length() < 8 || secret.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidUserException("La password va da 8 a 72 caratteri (le accentate contano doppio).");
        }
    }
}
