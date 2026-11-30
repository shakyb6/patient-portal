package com.patientportal.domain.identity.repository;

import com.patientportal.domain.identity.model.UserAccount;

import java.util.Optional;

public interface UserAccountRepository {

    Optional<UserAccount> findById(String accountId);

    Optional<UserAccount> findByEmail(String email);

    Optional<UserAccount> findByHolder(
            String holderId);

    void save(UserAccount account);
}