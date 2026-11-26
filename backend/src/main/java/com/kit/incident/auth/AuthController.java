package com.kit.incident.auth;

import com.kit.incident.auth.dto.AuthResponse;
import com.kit.incident.auth.dto.LoginRequest;
import com.kit.incident.auth.dto.RegisterRequest;
import com.kit.incident.auth.dto.UserSummaryDto;
import com.kit.incident.security.CustomUserDetails;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.registerEmployee(request);
    }

    @GetMapping("/me")
    public UserSummaryDto me(@AuthenticationPrincipal CustomUserDetails principal) {
        return authService.getCurrentUser(principal);
    }
}
