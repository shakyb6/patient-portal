package com.patientportal.infrastructure.security;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.identity.AuthenticationService;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class PortalJwtAuthenticationConverter implements Converter<Jwt, JwtAuthenticationToken> {
    private final AuthenticationService authenticationService;

    public PortalJwtAuthenticationConverter(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @Override
    public JwtAuthenticationToken convert(Jwt jwt) {
        AuthenticatedUser principal = authenticationService.resolveAccount(jwt.getSubject())
                .orElseThrow(() -> new InvalidBearerTokenException("Invalid access token"));
        return new JwtAuthenticationToken(jwt, principal, PortalAuthenticationProvider.authoritiesFor(principal));
    }
}
