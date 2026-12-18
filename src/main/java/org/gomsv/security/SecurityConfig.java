package org.gomsv.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(JdbcTemplate jdbc, PasswordEncoder encoder,
            @Value("${board.admin.username}") String configuredUsername,
            @Value("${board.admin.password}") String adminPassword) {
        String adminUsername = configuredUsername.strip().toLowerCase(Locale.ROOT);
        if (adminUsername.isEmpty() != adminPassword.isEmpty()
                || (!adminUsername.isEmpty() && !adminUsername.matches("[a-z0-9_]{3,30}"))
                || (!adminPassword.isEmpty() && (adminPassword.length() < 8
                    || adminPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72))) {
            throw new IllegalStateException("운영자 계정 설정을 확인하세요. 아이디는 3~30자, 비밀번호는 8자 이상 및 UTF-8 72바이트 이하여야 합니다.");
        }
        UserDetails admin = adminUsername.isEmpty() ? null
                : User.withUsername(adminUsername).password(encoder.encode(adminPassword)).roles("ADMIN").build();

        return username -> {
            String login = username.strip().toLowerCase(Locale.ROOT);
            if (admin != null && admin.getUsername().equals(login)) {
                return User.withUserDetails(admin).build();
            }
            List<String> matches = jdbc.queryForList(
                    "SELECT password_hash FROM board_users WHERE username = ?", String.class, login);
            if (matches.isEmpty()) {
                throw new UsernameNotFoundException("등록된 계정이 없습니다.");
            }
            return User.withUsername(login).password(matches.get(0)).roles("STUDENT").build();
        };
    }

    @Bean
    SecurityFilterChain web(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/board.js", "/board.css", "/assets/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/session", "/api/posts", "/api/posts/{id}").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/register").permitAll()
                        .requestMatchers("/api/manage/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").hasRole("STUDENT")
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) ->
                                error(response, 401, "로그인이 필요합니다."))
                        .accessDeniedHandler((request, response, error) ->
                                error(response, 403, "권한이 없거나 세션이 만료되었습니다.")))
                .formLogin(login -> login.loginProcessingUrl("/api/login")
                        .successHandler((request, response, auth) -> response.setStatus(204))
                        .failureHandler((request, response, error) ->
                                error(response, 401, "아이디 또는 비밀번호를 확인하세요."))
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/api/logout")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .build();
    }

    private static void error(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
