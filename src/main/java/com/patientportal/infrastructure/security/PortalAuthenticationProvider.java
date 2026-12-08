
package com.patientportal.infrastructure.security;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.identity.AuthenticationService;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PortalAuthenticationProvider implements AuthenticationProvider {

    private final AuthenticationService authenticationService;

    public PortalAuthenticationProvider(
            AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {

        String email = authentication.getName();
        Object credentials = authentication.getCredentials();

        if (credentials == null) {
            throw new BadCredentialsException("Invalid email or password");
        }

        String password = credentials.toString();

        AuthenticatedUser user = authenticationService
                .login(email, password)
                .orElseThrow(() ->
                        new BadCredentialsException(
                                "Invalid email or password"
                        )
                );

        return UsernamePasswordAuthenticationToken.authenticated(
                user,
                null,
                authoritiesFor(user)
        );
    }

    static List<SimpleGrantedAuthority> authoritiesFor(AuthenticatedUser user) {
        return user.roles()
                .stream()
                .map(role -> new SimpleGrantedAuthority(
                        "ROLE_" + role.name()
                ))
                .toList();
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class
                .isAssignableFrom(authentication);
    }
}
