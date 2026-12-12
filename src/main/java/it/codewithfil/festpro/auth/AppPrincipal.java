package it.codewithfil.festpro.auth;

import it.codewithfil.festpro.stations.Department;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The logged-in user, as kept in the session. */
public record AppPrincipal(long id, String username, Role role, Department department, boolean enabled,
        String secretStamp, Instant loginAt) implements UserDetails {

    static AppPrincipal of(User user, Instant loginAt) {
        return new AppPrincipal(user.getId(), user.getUsername(), user.getRole(), user.getDepartment(),
                user.isActive(), user.getSecretHash(), loginAt);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return secretStamp;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public String toString() {
        return "AppPrincipal[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}
