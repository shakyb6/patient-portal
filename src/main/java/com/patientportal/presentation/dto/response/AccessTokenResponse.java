package com.patientportal.presentation.dto.response;

public record AccessTokenResponse(String accessToken, String tokenType, long expiresIn) {
}
