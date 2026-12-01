package com.stream.forge.identity.application.exception;

import com.stream.forge.identity.domain.valueobject.AccountId;

public class AccountNotFoundException extends RuntimeException {

  public AccountNotFoundException(AccountId accountId) {
    super("Account not found: " + accountId.value());
  }
}
