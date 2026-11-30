package com.patientportal.infrastructure.persistence;

import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Repository
public class InMemoryUserAccountRepository
        implements UserAccountRepository {

    private final Map<String, UserAccount> accounts = new HashMap<>();

    @Override
    public Optional<UserAccount> findById(String accountId) {
        return Optional.ofNullable(accounts.get(accountId));
    }

    @Override
    public Optional<UserAccount> findByEmail(String email) {
        return accounts.values()
                .stream()
                .filter(account ->
                        account.getEmail().equalsIgnoreCase(email.trim()))
                .findFirst();
    }

    @Override
    public Optional<UserAccount> findByHolder(String holderId) {
        return accounts.values()
                .stream()
                .filter(account ->
                        account.getHolderId().equals(holderId))
                .findFirst();
    }

    @Override
    public void save(UserAccount account) {
        accounts.put(account.getAccountId(), account);
    }
}