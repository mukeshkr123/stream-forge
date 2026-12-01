package com.stream.forge.identity.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.domain.valueobject.ProfileName;

public final class Account {

  private final AccountId accountId;
  private final EmailAddress emailAddress;
  private final ProfileName profileName;
  private AccountStatus status;

  private final Instant createdAt;
  private Instant updatedAt;

  private final Long version;

  private Account(AccountId accountId, EmailAddress emailAddress, ProfileName profileName,
      AccountStatus status, Instant createdAt, Instant updatedAt, Long version) {
    this.accountId = Objects.requireNonNull(accountId, "Account ID cannot be null");
    this.emailAddress = Objects.requireNonNull(emailAddress, "Email address cannot be null");
    this.profileName = Objects.requireNonNull(profileName, "Profile name cannot be null");
    this.status = Objects.requireNonNull(status, "Account status cannot be null");
    this.createdAt = Objects.requireNonNull(createdAt, "Creation time cannot be null");
    this.updatedAt = Objects.requireNonNull(updatedAt, "Update time cannot be null");
    this.version = version;
  }

  public static Account create(EmailAddress emailAddress, ProfileName profileName, Instant now) {
    return new Account(AccountId.generate(), emailAddress, profileName,
        AccountStatus.ACTIVE, now, now, null);
  }

  public static Account rehydrate(AccountId accountId, EmailAddress emailAddress,
      ProfileName profileName, AccountStatus status, Instant createdAt, Instant updatedAt,
      Long version) {
    return new Account(accountId, emailAddress, profileName, status, createdAt, updatedAt, version);
  }

  public void activate(Instant now) {
    changeStatus(AccountStatus.ACTIVE, now);
  }

  public void suspend(Instant now) {
    changeStatus(AccountStatus.SUSPENDED, now);
  }

  public void deactivate(Instant now) {
    changeStatus(AccountStatus.DEACTIVATED, now);
  }

  private void changeStatus(AccountStatus status, Instant now) {
    Objects.requireNonNull(now, "Update time cannot be null");
    if (this.status != status) {
      this.status = status;
      this.updatedAt = now;
    }
  }

  public AccountId getAccountId() {
    return accountId;
  }

  public EmailAddress getEmailAddress() {
    return emailAddress;
  }

  public ProfileName getProfileName() {
    return profileName;
  }

  public AccountStatus getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public Long getVersion() {
    return version;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Account account && accountId.equals(account.accountId);
  }

  @Override
  public int hashCode() {
    return accountId.hashCode();
  }
}
