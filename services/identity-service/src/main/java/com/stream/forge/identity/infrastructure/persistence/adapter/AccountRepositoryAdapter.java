package com.stream.forge.identity.infrastructure.persistence.adapter;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.stream.forge.identity.domain.exception.DuplicateAccountEmailException;
import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.repository.AccountRepository;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.infrastructure.persistence.entity.AccountJpaEntity;
import com.stream.forge.identity.infrastructure.persistence.mapper.AccountMapper;
import com.stream.forge.identity.infrastructure.persistence.repository.AccountJpaRepository;

@Repository
@Transactional(readOnly = true)
public class AccountRepositoryAdapter implements AccountRepository {

  private final AccountJpaRepository accounts;
  private final AccountMapper mapper;

  public AccountRepositoryAdapter(AccountJpaRepository accounts, AccountMapper mapper) {
    this.accounts = accounts;
    this.mapper = mapper;
  }

  @Override
  public Optional<Account> findById(AccountId id) {
    return accounts.findById(id.value()).map(mapper::toDomain);
  }

  @Override
  public Optional<Account> findByEmail(EmailAddress email) {
    return accounts.findByCanonicalEmail(email.value()).map(mapper::toDomain);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<Account> findByIdForUpdate(AccountId id) {
    return accounts.findByIdForUpdate(id.value()).map(mapper::toDomain);
  }

  @Override
  @Transactional
  public Account create(Account account, String encodedCredential) {
    AccountJpaEntity entity = mapper.toNewEntity(account, encodedCredential);
    try {
      return mapper.toDomain(accounts.saveAndFlush(entity));
    } catch (DataIntegrityViolationException exception) {
      if (isDuplicateEmail(exception)) {
        throw new DuplicateAccountEmailException(exception);
      }
      throw exception;
    }
  }

  private static boolean isDuplicateEmail(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        return "23505".equals(violation.getSQLState())
            && "uk_accounts_email".equals(violation.getConstraintName());
      }
    }
    return false;
  }

  @Override
  @Transactional
  public Account update(Account account) {
    UUID id = account.getAccountId().value();
    AccountJpaEntity entity = accounts.findByIdForUpdate(id)
        .filter(current -> Objects.equals(current.getVersion(), account.getVersion()))
        .orElseThrow(() -> new ObjectOptimisticLockingFailureException(AccountJpaEntity.class, id));

    mapper.applyUpdate(account, entity);
    accounts.flush();
    return mapper.toDomain(entity);
  }
}
