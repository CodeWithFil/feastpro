package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditLog;
import it.codewithfil.festpro.stations.Department;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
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

    private final AuditLog audit;

    UserService(UserRepository users, PasswordEncoder encoder, AuditLog audit) {
        this.users = users;
        this.audit = audit;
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

    public User createAs(long adminId, String username, String secret, Role role, Department department) {
        var user = create(username, secret, role, department);
        audit.record(AuditAction.USER_CREATED, adminId, user.getUsername());
        return user;
    }

    @Transactional(readOnly = true)
    public List<User> list() {
        return users.findAll(Sort.by("username"));
    }

    public void setActive(long adminId, long userId, boolean active) {
        if (adminId == userId && !active) {
            throw new SelfDisableException();
        }
        var user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        user.setActive(active);
        audit.record(active ? AuditAction.USER_ENABLED : AuditAction.USER_DISABLED, adminId, user.getUsername());
    }

    public void resetSecret(long adminId, long userId, String secret) {
        var user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        checkSecret(user.getRole(), secret);
        user.resetSecret(encoder.encode(secret));
        audit.record(AuditAction.SECRET_RESET, adminId, user.getUsername());
    }

    public void changeOwnPassword(long userId, String currentPassword, String newPassword) {
        var user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        if (currentPassword == null || !encoder.matches(currentPassword, user.getSecretHash())) {
            throw new InvalidUserException("La password attuale non è corretta.");
        }
        checkSecret(user.getRole(), newPassword);
        if (currentPassword.equals(newPassword)) {
            throw new InvalidUserException("La nuova password deve essere diversa da quella attuale.");
        }
        user.changeOwnPassword(encoder.encode(newPassword));
        audit.record(AuditAction.PASSWORD_CHANGED, userId, user.getUsername());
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
