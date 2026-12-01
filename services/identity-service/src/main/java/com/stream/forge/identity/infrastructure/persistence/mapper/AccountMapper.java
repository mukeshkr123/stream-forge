package com.stream.forge.identity.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;

import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.infrastructure.persistence.entity.AccountJpaEntity;

@Component
public class AccountMapper {

  public Account toDomain(AccountJpaEntity entity) {
    return Account.rehydrate(new AccountId(entity.getId()), new EmailAddress(entity.getCanonicalEmail()),
        entity.getStatus(), entity.getCreatedAt(), entity.getUpdatedAt(), entity.getVersion());
  }

  public AccountJpaEntity toNewEntity(Account account, String encodedCredential) {
    if (account.getVersion() != null) {
      throw new IllegalArgumentException("A new account must have no persistence version");
    }

    return new AccountJpaEntity(account.getAccountId().value(), account.getEmailAddress().value(),
        encodedCredential, account.getStatus(), account.getCreatedAt(), account.getUpdatedAt());
  }

  public void applyUpdate(Account account, AccountJpaEntity entity) {
    entity.updateStatus(account.getStatus(), account.getUpdatedAt());
  }
}
