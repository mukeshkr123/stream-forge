package com.stream.forge.identity.application.exception;

import com.stream.forge.identity.domain.model.AccountStatus;

public class AccountNotActiveException extends RuntimeException {

  public AccountNotActiveException(AccountStatus status) {
    super("Account cannot create profiles while its status is " + status);
  }
}
