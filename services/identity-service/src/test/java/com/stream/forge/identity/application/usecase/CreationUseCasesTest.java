package com.stream.forge.identity.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.stream.forge.identity.application.exception.AccountNotActiveException;
import com.stream.forge.identity.application.exception.AccountNotFoundException;
import com.stream.forge.identity.application.exception.ProfileLimitReachedException;
import com.stream.forge.identity.application.usecase.CreateAccountUseCase.InitialProfile;
import com.stream.forge.identity.domain.exception.DuplicateAccountEmailException;
import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.model.AccountStatus;
import com.stream.forge.identity.domain.model.MaturityPolicy;
import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.repository.AccountRepository;
import com.stream.forge.identity.domain.repository.ProfileRepository;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.domain.valueobject.ProfileName;
import com.stream.forge.identity.testing.PostgresTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Import(PostgresTestConfiguration.class)
class CreationUseCasesTest {

  private static final String ENCODED_CREDENTIAL = "encoded-test-credential";

  private final EmailAddress email = new EmailAddress(UUID.randomUUID() + "@example.test");

  @Autowired
  private CreateAccountUseCase createAccount;

  @Autowired
  private CreateProfileUseCase createProfile;

  @Autowired
  private AccountRepository accounts;

  @Autowired
  private ProfileRepository profiles;

  @Autowired
  private Clock clock;

  @Autowired
  private PlatformTransactionManager transactions;

  @Autowired
  private JdbcTemplate jdbc;

  @AfterEach
  void removeTestAccount() {
    jdbc.update("""
        DELETE FROM identity.profiles
        WHERE account_id IN (SELECT id FROM identity.accounts WHERE canonical_email = ?)
        """, email.value());
    jdbc.update("DELETE FROM identity.accounts WHERE canonical_email = ?", email.value());
  }

  @Test
  void shouldCreateAccountAndInitialProfile() {
    ProfileName name = new ProfileName("First profile");
    Account account = createAccount.execute(email, ENCODED_CREDENTIAL,
        Optional.of(new InitialProfile(name, MaturityPolicy.TEEN)));

    assertEquals(AccountStatus.ACTIVE, account.getStatus());
    assertTrue(accounts.findByEmail(email).isPresent());
    assertEquals(1, profiles.countByAccountId(account.getAccountId()));
    Profile profile = profiles.findAllByAccountId(account.getAccountId()).getFirst();
    assertEquals(name, profile.getName());
    assertEquals(MaturityPolicy.TEEN, profile.getMaturityPolicy());
  }

  @Test
  void shouldRollBackAccountIfInitialProfileFails() {
    InitialProfile invalidProfile = new InitialProfile(new ProfileName("   "), MaturityPolicy.KIDS);

    assertThrows(DataIntegrityViolationException.class, () ->
        createAccount.execute(email, ENCODED_CREDENTIAL, Optional.of(invalidProfile)));

    assertTrue(accounts.findByEmail(email).isEmpty());
  }

  @Test
  void shouldReportDuplicateCanonicalEmailsFromTheDatabaseConstraint() {
    Account first = createAccount.execute(email, ENCODED_CREDENTIAL);
    EmailAddress sameEmail = new EmailAddress(" " + email.value().toUpperCase(Locale.ROOT) + " ");

    assertThrows(DuplicateAccountEmailException.class, () ->
        createAccount.execute(sameEmail, ENCODED_CREDENTIAL));

    assertEquals(first.getAccountId(), accounts.findByEmail(email).orElseThrow().getAccountId());
  }

  @Test
  void shouldValidateAccountDataBeforeCreatingAnAccount() {
    assertThrows(IllegalArgumentException.class, () ->
        createAccount.execute(new EmailAddress("missing-at-sign"), ENCODED_CREDENTIAL));
    assertThrows(IllegalArgumentException.class, () -> createAccount.execute(email, " "));

    assertTrue(accounts.findByEmail(email).isEmpty());
  }

  @Test
  void shouldRejectBlankProfileNames() {
    AccountId accountId = createAccount.execute(email, ENCODED_CREDENTIAL).getAccountId();

    assertThrows(DataIntegrityViolationException.class, () ->
        createProfile.execute(accountId, new ProfileName(" \t\n "), MaturityPolicy.TEEN));

    assertEquals(0, profiles.countByAccountId(accountId));
  }

  @Test
  void shouldRejectMissingAndDeactivatedAccounts() {
    assertThrows(AccountNotFoundException.class, () -> addProfile(AccountId.generate()));

    Account account = createAccount.execute(email, ENCODED_CREDENTIAL);
    account.deactivate(clock.instant());
    accounts.update(account);

    assertThrows(AccountNotActiveException.class, () -> addProfile(account.getAccountId()));
    assertEquals(0, profiles.countByAccountId(account.getAccountId()));
  }

  @Test
  void shouldRejectTheSecondConcurrentRequestForTheLastProfileSlot() throws Exception {
    AccountId accountId = createAccount.execute(email, ENCODED_CREDENTIAL).getAccountId();
    for (int index = 0; index < 4; index++) {
      addProfile(accountId);
    }

    assertConcurrentCreationFails(accountId, () -> addProfile(accountId), ProfileLimitReachedException.class);

    assertEquals(5, profiles.countByAccountId(accountId));
  }

  @Test
  void shouldRejectAProfileAfterAllFiveSlotsAreFilled() {
    AccountId accountId = createAccount.execute(email, ENCODED_CREDENTIAL).getAccountId();
    for (int index = 0; index < 5; index++) {
      addProfile(accountId);
    }

    assertThrows(ProfileLimitReachedException.class, () -> addProfile(accountId));
    assertEquals(5, profiles.countByAccountId(accountId));
  }

  @Test
  void shouldRecheckStatusAfterConcurrentSuspensionCommits() throws Exception {
    Account account = createAccount.execute(email, ENCODED_CREDENTIAL);
    account.suspend(clock.instant());

    assertConcurrentCreationFails(account.getAccountId(), () -> accounts.update(account),
        AccountNotActiveException.class);

    assertEquals(0, profiles.countByAccountId(account.getAccountId()));
  }

  @Test
  void shouldRejectAnOptimisticLockingConflictAcrossTransactions() throws Exception {
    AccountId accountId = createAccount.execute(email, ENCODED_CREDENTIAL).getAccountId();
    Profile created = addProfile(accountId);
    CountDownLatch originalVersionRead = new CountDownLatch(1);
    CountDownLatch firstTransactionFinished = new CountDownLatch(1);
    TransactionTemplate transaction = new TransactionTemplate(transactions);
    ProfileName committedName = new ProfileName("First rename");

    try (ExecutorService worker = Executors.newSingleThreadExecutor()) {
      Future<Profile> secondUpdate = worker.submit(() -> transaction.execute(status -> {
        Profile stale = profiles.findByAccountIdAndId(accountId, created.getId()).orElseThrow();
        assertEquals(created.getVersion(), stale.getVersion());
        originalVersionRead.countDown();
        await(firstTransactionFinished);
        stale.rename(new ProfileName("Second rename"), clock.instant());
        return profiles.update(stale);
      }));

      try {
        await(originalVersionRead);
        transaction.executeWithoutResult(status -> {
          Profile first = profiles.findByAccountIdAndId(accountId, created.getId()).orElseThrow();
          assertEquals(created.getVersion(), first.getVersion());
          first.rename(committedName, clock.instant());
          assertEquals(1L, profiles.update(first).getVersion());
        });
      } finally {
        firstTransactionFinished.countDown();
      }

      ExecutionException failure = assertThrows(ExecutionException.class,
          () -> secondUpdate.get(5, TimeUnit.SECONDS));
      assertInstanceOf(ObjectOptimisticLockingFailureException.class, failure.getCause());
      assertEquals(committedName,
          profiles.findByAccountIdAndId(accountId, created.getId()).orElseThrow().getName());
    }
  }

  private Profile addProfile(AccountId accountId) {
    return createProfile.execute(accountId, new ProfileName("Viewer"), MaturityPolicy.TEEN);
  }

  private void assertConcurrentCreationFails(AccountId accountId, Runnable firstWrite,
      Class<? extends RuntimeException> expectedFailure) throws Exception {
    try (ExecutorService worker = Executors.newSingleThreadExecutor()) {
      Future<Profile> request = new TransactionTemplate(transactions).execute(status -> {
        firstWrite.run();
        Integer blockingPid = jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class);
        Future<Profile> pending = worker.submit(() -> addProfile(accountId));
        awaitDatabaseLock(blockingPid, pending);
        return pending;
      });

      ExecutionException failure = assertThrows(ExecutionException.class,
          () -> request.get(5, TimeUnit.SECONDS));
      assertInstanceOf(expectedFailure, failure.getCause());
    }
  }

  private void awaitDatabaseLock(int blockingPid, Future<?> request) {
    long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
    while (System.nanoTime() < deadline) {
      assertFalse(request.isDone(), "The second request finished before the first transaction committed");
      Boolean blocked = jdbc.queryForObject("""
          SELECT EXISTS (
              SELECT 1 FROM pg_locks
              WHERE NOT granted AND ? = ANY(pg_blocking_pids(pid))
          )
          """, Boolean.class, blockingPid);
      if (Boolean.TRUE.equals(blocked)) {
        return;
      }
      LockSupport.parkNanos(Duration.ofMillis(20).toNanos());
    }
    fail("The second request never waited for the account row lock");
  }

  private static void await(CountDownLatch latch) {
    try {
      assertTrue(latch.await(5, TimeUnit.SECONDS), "The other transaction did not reach its checkpoint");
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      fail("Interrupted while waiting for the other transaction", exception);
    }
  }
}
