package com.patientportal.domain.identity.model;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class UserAccount {

    private final String accountId;
    private final AccountHolderType holderType;
    private final String holderId;
    private final String email;
    private final String passwordHash;
    private final Set<UserRole> roles;

    private AccountStatus status;

    public UserAccount(
            String accountId,
            AccountHolderType holderType,
            String holderId,
            String email,
            String passwordHash,
            Set<UserRole> roles) {

        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("Account ID is required");
        }

        if (holderType == null) {
            throw new IllegalArgumentException("Account holder type is required");
        }

        if (holderId == null || holderId.isBlank()) {
            throw new IllegalArgumentException("Account holder ID is required");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }

        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash is required");
        }

        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("At least one role is required");
        }

        this.accountId = accountId;
        this.holderType = holderType;
        this.holderId = holderId;
        this.email = email.trim().toLowerCase();
        this.passwordHash = passwordHash;
        this.roles = new HashSet<>(roles);
        this.status = AccountStatus.ACTIVE;
    }

    public boolean canLogin() {
        return status == AccountStatus.ACTIVE;
    }

    public boolean hasRole(UserRole role) {
        return roles.contains(role);
    }

    public void lock() {
        this.status = AccountStatus.LOCKED;
    }

    public void disable() {
        this.status = AccountStatus.DISABLED;
    }

    public void activate() {
        this.status = AccountStatus.ACTIVE;
    }

    public String getAccountId() {
        return accountId;
    }

    public AccountHolderType getHolderType() {
        return holderType;
    }

    public String getHolderId() {
        return holderId;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Set<UserRole> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public AccountStatus getStatus() {
        return status;
    }
}