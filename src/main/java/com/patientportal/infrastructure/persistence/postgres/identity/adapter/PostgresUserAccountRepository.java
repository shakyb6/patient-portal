package com.patientportal.infrastructure.persistence.postgres.identity.adapter;

import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.infrastructure.persistence.postgres.identity.mapper.UserAccountMapper;
import com.patientportal.infrastructure.persistence.postgres.identity.repository.UserAccountJpaRepository;

import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PostgresUserAccountRepository
        implements UserAccountRepository {

    private final UserAccountJpaRepository jpaRepository;
    private final UserAccountMapper mapper;

    public PostgresUserAccountRepository(
            UserAccountJpaRepository jpaRepository,
            UserAccountMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<UserAccount> findById(String accountId) {

        return jpaRepository.findById(accountId)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<UserAccount> findByEmail(String email) {

        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return jpaRepository
                .findByEmailIgnoreCase(email.trim())
                .map(mapper::toDomain);
    }

    @Override
    public Optional<UserAccount> findByHolder(String holderId) {

        return jpaRepository.findByHolderId(holderId)
                .map(mapper::toDomain);
    }

    @Override
    public void save(UserAccount account) {

        jpaRepository.save(mapper.toEntity(account));
    }
}