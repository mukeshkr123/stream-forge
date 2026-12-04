package com.stream.forge.identity.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.stream.forge.identity.domain.model.AccountStatus;

class IdentityPrincipalTest {

  private static final UUID ACCOUNT_ID = UUID.fromString("919ff3d1-51b9-4aa4-b911-e8c05e232dd1");
  private static final String EMAIL = "user@example.test";
  private static final String PASSWORD_HASH = "encoded-password";

  @Test
  void exposesTheAccountIdentityAndEnablesActiveAccounts() {
    var principal = new IdentityPrincipal(ACCOUNT_ID, EMAIL, PASSWORD_HASH, AccountStatus.ACTIVE);

    assertEquals(ACCOUNT_ID, principal.getAccountId());
    assertEquals(EMAIL, principal.getUsername());
    assertEquals(PASSWORD_HASH, principal.getPassword());
    assertTrue(principal.isEnabled());
    assertTrue(principal.isAccountNonExpired());
    assertTrue(principal.isCredentialsNonExpired());
    assertTrue(principal.isAccountNonLocked());
    assertTrue(principal.getAuthorities().isEmpty());
  }

  @ParameterizedTest
  @EnumSource(value = AccountStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
  void disablesInactiveAccounts(AccountStatus status) {
    var principal = new IdentityPrincipal(ACCOUNT_ID, EMAIL, PASSWORD_HASH, status);

    assertFalse(principal.isEnabled());
  }
}
