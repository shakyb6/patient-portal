
package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.presentation.dto.request.LoginRequest;
import com.patientportal.presentation.dto.response.LoginResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contextRepository;
    private final SessionAuthenticationStrategy sessionStrategy;

    private final SecurityContextHolderStrategy contextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    public AuthController(
            AuthenticationManager authenticationManager,
            SecurityContextRepository contextRepository,
            SessionAuthenticationStrategy sessionStrategy) {

        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.sessionStrategy = sessionStrategy;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        try {
            Authentication authentication =
                    authenticationManager.authenticate(
                            UsernamePasswordAuthenticationToken.unauthenticated(
                                    request.email(),
                                    request.password()
                            )
                    );

            sessionStrategy.onAuthentication(
                    authentication,
                    httpRequest,
                    httpResponse
            );

            SecurityContext context =
                    contextHolderStrategy.createEmptyContext();

            context.setAuthentication(authentication);
            contextHolderStrategy.setContext(context);

            contextRepository.saveContext(
                    context,
                    httpRequest,
                    httpResponse
            );

            AuthenticatedUser user =
                    (AuthenticatedUser) authentication.getPrincipal();

            LoginResponse response = new LoginResponse(
                    user.accountId(),
                    user.holderType(),
                    user.holderId(),
                    user.roles(),
                    "Login successful"
            );

            return ResponseEntity.ok(response);

        } catch (BadCredentialsException exception) {

            contextHolderStrategy.clearContext();

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .build();
        }
    }

    @GetMapping("/me")
    public ResponseEntity<LoginResponse> currentUser(
            @AuthenticationPrincipal AuthenticatedUser user) {

        LoginResponse response = new LoginResponse(
                user.accountId(),
                user.holderType(),
                user.holderId(),
                user.roles(),
                "Authenticated user"
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/csrf")
    public ResponseEntity<String> csrfToken(CsrfToken csrfToken) {
        return ResponseEntity.ok(csrfToken.getToken());
    }
}
