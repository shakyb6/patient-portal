package com.patientportal.application.identity;

import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserRole;

import java.util.Set;

public record AuthenticatedUser(
        String accountId,
        AccountHolderType holderType,
        String holderId,
        Set<UserRole> roles
) {
    public boolean hasRole(UserRole role) {
        return roles.contains(role);
    }
}