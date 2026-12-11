package it.codewithfil.festpro.auth;

import java.time.Clock;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final Clock clock;

    AppUserDetailsService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return users.findByUsername(UserService.normalize(username))
                .map(user -> AppPrincipal.of(user, clock.instant()))
                .orElseThrow(() -> new UsernameNotFoundException("unknown user"));
    }
}
