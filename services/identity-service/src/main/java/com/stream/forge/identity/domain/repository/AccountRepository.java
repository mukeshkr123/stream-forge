package com.stream.forge.identity.domain.repository;

import java.util.Optional;

import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;

public interface AccountRepository {

  Optional<Account> findById(AccountId id);

  Optional<Account> findByEmail(EmailAddress email);

  Optional<Account> findByIdForUpdate(AccountId id);

  Account create(Account account, String encodedCredential);

  Account update(Account account);
}