package com.patientportal.presentation.dto.response;

import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserRole;

import java.util.Set;

public record LoginResponse(
        String accountId,
        AccountHolderType holderType,
        String holderId,
        Set<UserRole> roles,
        String message
) {
}
