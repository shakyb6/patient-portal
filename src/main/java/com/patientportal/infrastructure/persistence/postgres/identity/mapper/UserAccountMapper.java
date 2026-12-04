package com.patientportal.infrastructure.persistence.postgres.identity.mapper;

import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.infrastructure.persistence.postgres.identity.entity.UserAccountJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class UserAccountMapper {

    public UserAccountJpaEntity toEntity(UserAccount account) {

        return new UserAccountJpaEntity(
                account.getAccountId(),
                account.getHolderType(),
                account.getHolderId(),
                account.getEmail(),
                account.getPasswordHash(),
                account.getRoles(),
                account.getStatus()
        );
    }

    public UserAccount toDomain(UserAccountJpaEntity entity) {

        UserAccount account = new UserAccount(
                entity.getAccountId(),
                entity.getHolderType(),
                entity.getHolderId(),
                entity.getEmail(),
                entity.getPasswordHash(),
                entity.getRoles()
        );

        switch (entity.getStatus()) {
            case ACTIVE -> account.activate();
            case LOCKED -> account.lock();
            case DISABLED -> account.disable();
        }

        return account;
    }
}