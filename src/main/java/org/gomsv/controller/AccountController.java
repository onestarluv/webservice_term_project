package org.gomsv.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Locale;
import org.gomsv.common.ApiResponse;
import org.gomsv.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AccountController {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final String adminUsername;

    public AccountController(JdbcTemplate jdbc, PasswordEncoder passwords,
            @Value("${board.admin.username}") String adminUsername) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.adminUsername = adminUsername.strip().toLowerCase(Locale.ROOT);
    }

    @GetMapping("/api/session")
    public ApiResponse<Session> session(Principal principal, CsrfToken csrf) {
        String username = principal == null ? null : principal.getName();
        return ApiResponse.success(new Session(username, adminUsername.equals(username), csrf.getToken()));
    }

    @PostMapping("/api/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Void> register(@Valid @RequestBody Registration registration) {
        String username = registration.username().toLowerCase(Locale.ROOT);
        if (registration.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
        }
        if (adminUsername.equals(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다.");
        }
        try {
            jdbc.update("INSERT INTO board_users (username, password_hash) VALUES (?, ?)",
                    username, passwords.encode(registration.password()));
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다.");
        }
        return ApiResponse.success(null);
    }

    public record Session(String username, boolean admin, String csrf) {}

    public record Registration(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,30}", message = "아이디는 영문, 숫자, 밑줄 3~30자입니다.")
            String username,
            @NotBlank @Size(min = 8, max = 72, message = "비밀번호는 8~72자입니다.")
            String password) {}
}
