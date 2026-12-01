package domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.model.AccountStatus;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.domain.valueobject.ProfileName;

class AccountTest {

  private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");
  private static final EmailAddress EMAIL = new EmailAddress("viewer@example.com");
  private static final ProfileName PROFILE_NAME = new ProfileName("Viewer");
  private static final AccountId ACCOUNT_ID =
      new AccountId(UUID.fromString("00000000-0000-0000-0000-000000000001"));

  @Test
  void shouldCreateActiveAccountWithAnIdAndNoStoredVersion() {
    Account account = Account.create(EMAIL, PROFILE_NAME, CREATED_AT);

    assertNotNull(account.getAccountId());
    assertEquals(EMAIL, account.getEmailAddress());
    assertEquals(PROFILE_NAME, account.getProfileName());
    assertEquals(AccountStatus.ACTIVE, account.getStatus());
    assertEquals(CREATED_AT, account.getCreatedAt());
    assertEquals(CREATED_AT, account.getUpdatedAt());
    assertNull(account.getVersion());
  }

  @Test
  void shouldRestoreStoredAccountState() {
    Instant updatedAt = CREATED_AT.plusSeconds(60);
    Account account = Account.rehydrate(ACCOUNT_ID, EMAIL, PROFILE_NAME,
        AccountStatus.SUSPENDED, CREATED_AT, updatedAt, 3L);

    assertEquals(ACCOUNT_ID, account.getAccountId());
    assertEquals(EMAIL, account.getEmailAddress());
    assertEquals(PROFILE_NAME, account.getProfileName());
    assertEquals(AccountStatus.SUSPENDED, account.getStatus());
    assertEquals(CREATED_AT, account.getCreatedAt());
    assertEquals(updatedAt, account.getUpdatedAt());
    assertEquals(3L, account.getVersion());
  }

  @Test
  void shouldUpdateTimestampForEachStatusChange() {
    Account account = Account.create(EMAIL, PROFILE_NAME, CREATED_AT);
    Instant suspendedAt = CREATED_AT.plusSeconds(60);
    Instant deactivatedAt = suspendedAt.plusSeconds(60);
    Instant activatedAt = deactivatedAt.plusSeconds(60);

    account.suspend(suspendedAt);
    assertEquals(AccountStatus.SUSPENDED, account.getStatus());
    assertEquals(suspendedAt, account.getUpdatedAt());

    account.deactivate(deactivatedAt);
    assertEquals(AccountStatus.DEACTIVATED, account.getStatus());
    assertEquals(deactivatedAt, account.getUpdatedAt());

    account.activate(activatedAt);
    assertEquals(AccountStatus.ACTIVE, account.getStatus());
    assertEquals(activatedAt, account.getUpdatedAt());
    assertEquals(CREATED_AT, account.getCreatedAt());
  }

  @Test
  void shouldKeepTimestampWhenStatusIsAlreadySet() {
    Account account = Account.create(EMAIL, PROFILE_NAME, CREATED_AT);

    account.activate(CREATED_AT.plusSeconds(60));

    assertEquals(CREATED_AT, account.getUpdatedAt());
  }

  @Test
  void shouldRejectStatusChangeWithoutATimestamp() {
    Account account = Account.create(EMAIL, PROFILE_NAME, CREATED_AT);

    assertThrows(NullPointerException.class, () -> account.suspend(null));
    assertEquals(AccountStatus.ACTIVE, account.getStatus());
    assertEquals(CREATED_AT, account.getUpdatedAt());
  }

  @Test
  void shouldCompareAccountsById() {
    Account first = Account.rehydrate(ACCOUNT_ID, EMAIL, PROFILE_NAME,
        AccountStatus.ACTIVE, CREATED_AT, CREATED_AT, 1L);
    Account sameId = Account.rehydrate(ACCOUNT_ID, EMAIL, PROFILE_NAME,
        AccountStatus.SUSPENDED, CREATED_AT, CREATED_AT.plusSeconds(60), 2L);
    AccountId differentId =
        new AccountId(UUID.fromString("00000000-0000-0000-0000-000000000002"));
    Account differentAccount = Account.rehydrate(differentId, EMAIL, PROFILE_NAME,
        AccountStatus.ACTIVE, CREATED_AT, CREATED_AT, 1L);

    assertEquals(first, sameId);
    assertEquals(first.hashCode(), sameId.hashCode());
    assertNotEquals(first, differentAccount);
  }
}
