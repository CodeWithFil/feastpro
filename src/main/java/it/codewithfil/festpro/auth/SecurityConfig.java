package it.codewithfil.festpro.auth;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.SecurityContextHolderFilter;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, LoginHandlers login, UserRepository users,
            Clock clock, LoginThrottle throttle) {
        var loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        var forbiddenPage = new AccessDeniedHandlerImpl();
        return http
                .addFilterAfter(new SessionGuardFilter(users, clock), SecurityContextHolderFilter.class)
                .addFilterBefore(new LoginThrottleFilter(throttle), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // The request was checked when it started; a stream that ends later (session gone,
                        // user disabled) is dispatched once more and must not fail on a committed response.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                        .requestMatchers("/login", "/css/**").permitAll()
                        .requestMatchers("/api/admin/**", "/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/me/password", "/change-password").hasAnyRole("CASHIER", "STATION")
                        .requestMatchers("/api/me", "/api/stream").authenticated()
                        .requestMatchers("/api/stations/**", "/station/**").hasAnyRole("STATION", "ADMIN")
                        .requestMatchers("/cashier/**").hasRole("CASHIER")
                        .requestMatchers("/api/tickets/*/deliver", "/api/tickets/*/undo")
                        .hasAnyRole("STATION", "WAITER")
                        .requestMatchers("/api/order-lines/*/void", "/api/bills/*/close", "/api/cashier/**",
                                "/api/archive/**", "/api/counter-sales", "/api/products/*/availability", "/api/bills/*/pdf")
                        .hasRole("CASHIER")
                        .requestMatchers("/api/bills/*/discount", "/api/bills/*/reopen").hasRole("ADMIN")
                        .requestMatchers("/api/reports/festival/**").hasRole("ADMIN")
                        .requestMatchers("/api/reports/**").hasRole("CASHIER")
                        // Anything else under /api is for waiters and above, unless opened explicitly.
                        .requestMatchers("/api/**", "/waiter/**").hasRole("WAITER")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .successHandler(login::succeeded)
                        .failureHandler(login::failed))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) -> {
                            if (isApi(request)) {
                                Problems.write(response, HttpStatus.UNAUTHORIZED, "Devi accedere.");
                            } else {
                                loginPage.commence(request, response, error);
                            }
                        })
                        .accessDeniedHandler((request, response, error) -> {
                            if (!isApi(request)) {
                                forbiddenPage.handle(request, response, error);
                            } else if (SecurityContextHolder.getContext().getAuthentication() == null) {
                                // A fetch whose session is gone fails the CSRF check first.
                                Problems.write(response, HttpStatus.UNAUTHORIZED, "Devi accedere.");
                            } else {
                                Problems.write(response, HttpStatus.FORBIDDEN, "Operazione non consentita.");
                            }
                        }))
                .build();
    }

    static boolean isApi(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/api/");
    }

    @Bean
    RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.fromHierarchy("""
                ROLE_ADMIN > ROLE_CASHIER
                ROLE_CASHIER > ROLE_WAITER""");
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
