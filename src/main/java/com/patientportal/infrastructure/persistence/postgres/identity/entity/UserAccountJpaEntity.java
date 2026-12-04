package com.patientportal.infrastructure.persistence.postgres.identity.entity;

import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.AccountStatus;
import com.patientportal.domain.identity.model.UserRole;
import jakarta.persistence.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "user_accounts")
public class UserAccountJpaEntity {

    @Id
    @Column(name = "account_id")
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "holder_type", nullable = false)
    private AccountHolderType holderType;

    @Column(name = "holder_id", nullable = false, unique = true)
    private String holderId;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "account_roles",
            joinColumns = @JoinColumn(name = "account_id"),
            uniqueConstraints = @UniqueConstraint(
                    columnNames = {"account_id", "role"}
            )
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Set<UserRole> roles = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    protected UserAccountJpaEntity() {
    }

    public UserAccountJpaEntity(
            String accountId,
            AccountHolderType holderType,
            String holderId,
            String email,
            String passwordHash,
            Set<UserRole> roles,
            AccountStatus status
    ) {
        this.accountId = accountId;
        this.holderType = holderType;
        this.holderId = holderId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.roles = new HashSet<>(roles);
        this.status = status;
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
        return roles;
    }

    public AccountStatus getStatus() {
        return status;
    }
}