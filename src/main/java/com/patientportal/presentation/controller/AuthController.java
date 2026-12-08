package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.infrastructure.security.JwtAccessTokens;
import com.patientportal.presentation.dto.request.LoginRequest;
import com.patientportal.presentation.dto.response.AccessTokenResponse;
import com.patientportal.presentation.dto.response.LoginResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtAccessTokens accessTokens;

    public AuthController(AuthenticationManager authenticationManager, JwtAccessTokens accessTokens) {
        this.authenticationManager = authenticationManager;
        this.accessTokens = accessTokens;
    }

    @PostMapping("/login")
    public ResponseEntity<AccessTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
            AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
            AccessTokenResponse response = new AccessTokenResponse(
                    accessTokens.issue(user.accountId()), "Bearer", JwtAccessTokens.LIFETIME.toSeconds());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
        } catch (BadCredentialsException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

    @GetMapping("/me")
    public ResponseEntity<LoginResponse> currentUser(@AuthenticationPrincipal AuthenticatedUser user) {
        LoginResponse response = new LoginResponse(
                user.accountId(),
                user.holderType(),
                user.holderId(),
                user.roles(),
                "Authenticated user"
        );
        return ResponseEntity.ok(response);
    }
}
