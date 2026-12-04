package com.stream.forge.identity.infrastructure.security;

import java.util.List;
import java.util.UUID;

import org.springframework.security.core.userdetails.User;

import com.stream.forge.identity.domain.model.AccountStatus;

public class IdentityPrincipal extends User {

  private final UUID accountId;

  public IdentityPrincipal(UUID accountId, String email, String passwordHash, AccountStatus status) {
    super(email, passwordHash, status == AccountStatus.ACTIVE, true, true, true, List.of());
    this.accountId = accountId;
  }

  public UUID getAccountId() {
    return accountId;
  }
}
