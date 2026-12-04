package com.stream.forge.identity.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Instant;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

import com.stream.forge.identity.domain.exception.DuplicateAccountEmailException;
import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.infrastructure.persistence.adapter.AccountRepositoryAdapter;
import com.stream.forge.identity.infrastructure.persistence.mapper.AccountMapper;
import com.stream.forge.identity.infrastructure.persistence.repository.AccountJpaRepository;

class AccountRepositoryAdapterTest {

  private final AccountJpaRepository accounts = mock(AccountJpaRepository.class);
  private final AccountRepositoryAdapter adapter = new AccountRepositoryAdapter(accounts, new AccountMapper());
  private final Account account = Account.create(new EmailAddress("user@example.test"), Instant.EPOCH);

  @Test
  void translatesAnEmailUniqueViolationWithAnIntermediateCause() {
    var failure = new DataIntegrityViolationException("could not save account",
        new IllegalStateException(violation("23505", "uk_accounts_email")));
    when(accounts.saveAndFlush(any())).thenThrow(failure);

    var duplicate = assertThrows(DuplicateAccountEmailException.class,
        () -> adapter.create(account, "encoded-password"));
    assertSame(failure, duplicate.getCause());
  }

  @ParameterizedTest
  @CsvSource({"23505, accounts_pkey", "23514, uk_accounts_email"})
  void propagatesOtherIntegrityViolations(String sqlState, String constraint) {
    var failure = new DataIntegrityViolationException("could not save account", violation(sqlState, constraint));
    when(accounts.saveAndFlush(any())).thenThrow(failure);

    assertSame(failure, assertThrows(DataIntegrityViolationException.class,
        () -> adapter.create(account, "encoded-password")));
  }

  private static ConstraintViolationException violation(String sqlState, String constraint) {
    return new ConstraintViolationException("constraint violation", new SQLException("test failure", sqlState),
        constraint);
  }
}
