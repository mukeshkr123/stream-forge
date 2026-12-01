package com.stream.forge.identity.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.model.AccountStatus;
import com.stream.forge.identity.domain.model.MaturityPolicy;
import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.repository.AccountRepository;
import com.stream.forge.identity.domain.repository.ProfileRepository;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.domain.valueobject.ProfileName;
import com.stream.forge.identity.infrastructure.persistence.repository.AccountJpaRepository;
import com.stream.forge.identity.testing.PostgresTestConfiguration;

import jakarta.persistence.EntityManager;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Import(PostgresTestConfiguration.class)
@Transactional
class RepositoryAdaptersTest {

  private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");
  private static final Instant UPDATED_AT = CREATED_AT.plusSeconds(60);
  private static final String ENCODED_CREDENTIAL = "encoded-test-credential";

  @Autowired
  private AccountRepository accounts;

  @Autowired
  private AccountJpaRepository accountEntities;

  @Autowired
  private ProfileRepository profiles;

  @Autowired
  private EntityManager entityManager;

  @Test
  void shouldPersistAccountsAndRejectStaleStatusUpdates() {
    Account created = createAccount();
    assertEquals(0L, created.getVersion());
    entityManager.clear();

    Account stale = accounts.findByEmail(created.getEmailAddress()).orElseThrow();
    Account account = accounts.findByIdForUpdate(created.getAccountId()).orElseThrow();
    assertEquals(created.getAccountId(), stale.getAccountId());
    assertEquals(CREATED_AT, account.getCreatedAt());
    assertEquals(AccountStatus.ACTIVE, account.getStatus());

    account.suspend(UPDATED_AT);
    assertEquals(1L, accounts.update(account).getVersion());
    entityManager.clear();

    Account stored = accounts.findById(created.getAccountId()).orElseThrow();
    assertEquals(AccountStatus.SUSPENDED, stored.getStatus());
    assertEquals(UPDATED_AT, stored.getUpdatedAt());
    assertEquals(ENCODED_CREDENTIAL, accountEntities.findById(created.getAccountId().value())
        .orElseThrow().getPasswordHash());

    stale.deactivate(UPDATED_AT);
    assertThrows(ObjectOptimisticLockingFailureException.class, () -> accounts.update(stale));
  }

  @Test
  void shouldScopeProfilesByOwnerAndRejectStaleUpdates() {
    AccountId owner = createAccount().getAccountId();
    AccountId otherOwner = createAccount().getAccountId();
    ProfileName originalName = new ProfileName("Viewer");
    Profile created = profiles.create(Profile.create(owner, originalName, MaturityPolicy.TEEN, CREATED_AT));
    assertEquals(0L, created.getVersion());
    entityManager.clear();

    assertTrue(profiles.findByAccountIdAndId(otherOwner, created.getId()).isEmpty());
    assertEquals(0L, profiles.countByAccountId(otherOwner));
    assertEquals(1L, profiles.countByAccountId(owner));
    assertEquals(List.of(created.getId()), profiles.findAllByAccountId(owner).stream()
        .map(Profile::getId).toList());

    Profile stale = profiles.findByAccountIdAndId(owner, created.getId()).orElseThrow();
    Profile profile = profiles.findByAccountIdAndId(owner, created.getId()).orElseThrow();
    assertEquals(originalName, profile.getName());
    ProfileName newName = new ProfileName("Renamed");
    profile.rename(newName, UPDATED_AT);
    profile.changeMaturityPolicy(MaturityPolicy.KIDS, UPDATED_AT);
    assertEquals(1L, profiles.update(profile).getVersion());
    entityManager.clear();

    Profile stored = profiles.findByAccountIdAndId(owner, created.getId()).orElseThrow();
    assertEquals(newName, stored.getName());
    assertEquals(MaturityPolicy.KIDS, stored.getMaturityPolicy());
    assertEquals(UPDATED_AT, stored.getUpdatedAt());
    assertThrows(ObjectOptimisticLockingFailureException.class, () -> profiles.update(stale));
  }

  @Test
  void shouldRejectAProfileWithANonexistentAccountId() {
    Profile orphan = Profile.create(AccountId.generate(), new ProfileName("Viewer"),
        MaturityPolicy.TEEN, CREATED_AT);

    DataIntegrityViolationException failure =
        assertThrows(DataIntegrityViolationException.class, () -> profiles.create(orphan));
    assertEquals("23503", assertInstanceOf(SQLException.class, failure.getMostSpecificCause()).getSQLState());
  }

  @Test
  void shouldRejectPersistedObjectsOnCreate() {
    Account account = createAccount();
    Profile profile = profiles.create(Profile.create(account.getAccountId(), new ProfileName("Viewer"),
        MaturityPolicy.TEEN, CREATED_AT));

    assertThrows(InvalidDataAccessApiUsageException.class,
        () -> accounts.create(account, ENCODED_CREDENTIAL));
    assertThrows(InvalidDataAccessApiUsageException.class, () -> profiles.create(profile));
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void shouldRequireAnExistingTransactionForAccountLocking() {
    AccountId accountId = AccountId.generate();

    assertThrows(IllegalTransactionStateException.class, () -> accounts.findByIdForUpdate(accountId));
  }

  private Account createAccount() {
    EmailAddress email = new EmailAddress(UUID.randomUUID() + "@example.test");
    return accounts.create(Account.create(email, CREATED_AT), ENCODED_CREDENTIAL);
  }
}
