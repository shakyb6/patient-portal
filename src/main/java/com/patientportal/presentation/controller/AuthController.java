
package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.identity.AuthenticationService;
import com.patientportal.presentation.dto.request.LoginRequest;
import com.patientportal.presentation.dto.response.LoginResponse;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {

        Optional<AuthenticatedUser> result =
                authenticationService.login(
                        request.email(),
                        request.password()
                );

        if (result.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .build();
        }

        AuthenticatedUser user = result.get();

        LoginResponse response = new LoginResponse(
                user.accountId(),
                user.holderType(),
                user.holderId(),
                user.roles(),
                "Login successful"
        );

        return ResponseEntity.ok(response);
    }
}
