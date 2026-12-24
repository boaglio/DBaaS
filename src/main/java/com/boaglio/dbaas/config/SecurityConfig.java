package com.boaglio.dbaas.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.Assert;

/**
 * API security: whoever writes to the catalog decides which SQL runs on the
 * database, so only "admin" can use it. "user" can only run stored queries.
 */
@Configuration
public class SecurityConfig {

    static final String ADMIN = "ADMIN";
    static final String USER = "USER";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/catalog/**").hasRole(ADMIN)
                        .requestMatchers("/", "/index.html", "/favicon.ico", "/*.png", "/*.svg", "/webjars/**",
                                "/api/host", "/api/time", "/actuator/health", "/actuator/info", "/error")
                        .permitAll()
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults())
                // No session or login form. State-changing calls need a JSON body or PUT/DELETE,
                // which browsers do not send across sites without CORS permission (not granted here).
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(PasswordEncoder encoder,
            @Value("${dbaas.security.admin-password}") String adminPassword,
            @Value("${dbaas.security.user-password}") String userPassword) {
        Assert.hasText(adminPassword, "DBAAS_ADMIN_PASSWORD must not be empty");
        Assert.hasText(userPassword, "DBAAS_USER_PASSWORD must not be empty");
        return new InMemoryUserDetailsManager(
                User.withUsername("admin").password(encoder.encode(adminPassword)).roles(ADMIN, USER).build(),
                User.withUsername("user").password(encoder.encode(userPassword)).roles(USER).build());
    }

}
