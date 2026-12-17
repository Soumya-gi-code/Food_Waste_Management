package com.lnct.food.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Who can do what:
 *  - public:  home page, register, login, statistics, leaderboard, list of available food
 *  - DONOR :  post food, accept / reject requests, mark collected, see own donations
 *  - NGO   :  request food, see own requests
 * Passwords are stored as BCrypt hashes. The session cookie (JSESSIONID) keeps the user logged in.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper mapper,
                                           SecurityContextRepository repository) throws Exception {
        http
                .csrf(csrf -> csrf.disable())   // REST API used by our own page; session cookie is SameSite=Lax
                .securityContext(sc -> sc.securityContextRepository(repository))
                .authorizeHttpRequests(auth -> auth
                        // public
                        .requestMatchers(HttpMethod.POST, "/api/donors", "/api/ngos", "/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me", "/api/events", "/api/events/poll").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/donations/available", "/api/donations/statistics",
                                "/api/donations/leaderboard", "/api/donations", "/api/donations/{id}").permitAll()
                        // donor only
                        .requestMatchers(HttpMethod.POST, "/api/donations").hasRole("DONOR")
                        .requestMatchers(HttpMethod.PUT, "/api/donations/*/status", "/api/requests/**").hasRole("DONOR")
                        .requestMatchers(HttpMethod.GET, "/api/donations/*/requests", "/api/donors/*/donations").hasRole("DONOR")
                        // NGO only
                        .requestMatchers(HttpMethod.POST, "/api/donations/*/request").hasRole("NGO")
                        .requestMatchers(HttpMethod.GET, "/api/ngos/*/requests").hasRole("NGO")
                        // everything under /api that is not listed above needs a login; pages and static files are open
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> json(mapper, res, HttpStatus.UNAUTHORIZED,
                                "Please log in first"))
                        .accessDeniedHandler((req, res, e) -> json(mapper, res, HttpStatus.FORBIDDEN,
                                "Your role is not allowed to do this")));
        return http.build();
    }

    private void json(ObjectMapper mapper, jakarta.servlet.http.HttpServletResponse res, HttpStatus status,
                      String message) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(res.getWriter(), Map.of("timestamp", LocalDateTime.now().toString(),
                "status", status.value(), "error", status.getReasonPhrase(), "message", message));
    }
}
