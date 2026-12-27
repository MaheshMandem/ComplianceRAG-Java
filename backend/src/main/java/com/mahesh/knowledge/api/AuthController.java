package com.mahesh.knowledge.api;

import com.mahesh.knowledge.api.dto.KnowledgeDtos.AuthResponse;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.LoginRequest;
import com.mahesh.knowledge.security.AuthenticatedUser;
import com.mahesh.knowledge.security.DemoUserDirectory;
import com.mahesh.knowledge.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final DemoUserDirectory userDirectory;
    private final JwtService jwtService;

    public AuthController(DemoUserDirectory userDirectory, JwtService jwtService) {
        this.userDirectory = userDirectory;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        AuthenticatedUser user = userDirectory.authenticate(request.username(), request.password())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, user.username(), user.displayName(), user.tenantId(), user.role());
    }

    @GetMapping("/me")
    public AuthenticatedUser me(@AuthenticationPrincipal AuthenticatedUser user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        return user;
    }
}
