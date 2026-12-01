package com.stream.forge.identity.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.ProfileId;
import com.stream.forge.identity.domain.valueobject.ProfileName;

public final class Profile {
  private final ProfileId id;
  private final AccountId accountId;

  private ProfileName name;
  private MaturityPolicy maturityPolicy;

  private final Instant createdAt;
  private Instant updatedAt;

  private final Long version;

  private Profile(ProfileId id, AccountId accountId, ProfileName name, MaturityPolicy maturityPolicy,
      Instant createdAt, Instant updatedAt, Long version) {
    this.id = Objects.requireNonNull(id, "Profile ID cannot be null");
    this.accountId = Objects.requireNonNull(accountId, "Account ID cannot be null");
    this.name = Objects.requireNonNull(name, "Profile name cannot be null");
    this.maturityPolicy = Objects.requireNonNull(maturityPolicy, "Maturity policy cannot be null");
    this.createdAt = Objects.requireNonNull(createdAt, "Creation time cannot be null");
    this.updatedAt = Objects.requireNonNull(updatedAt, "Update time cannot be null");
    this.version = version;
  }

  public static Profile create(AccountId accountId, ProfileName name,
      MaturityPolicy maturityPolicy, Instant now) {
    ProfileId id = new ProfileId(UUID.randomUUID().toString());
    return new Profile(id, accountId, name, maturityPolicy, now, now, null);
  }

  public static Profile rehydrate(ProfileId id, AccountId accountId, ProfileName name,
      MaturityPolicy maturityPolicy, Instant createdAt, Instant updatedAt, Long version) {
    return new Profile(id, accountId, name, maturityPolicy, createdAt, updatedAt, version);
  }

  public void rename(ProfileName name, Instant now) {
    Objects.requireNonNull(name, "Profile name cannot be null");
    Objects.requireNonNull(now, "Update time cannot be null");
    if (!this.name.equals(name)) {
      this.name = name;
      this.updatedAt = now;
    }
  }

  public void changeMaturityPolicy(MaturityPolicy maturityPolicy, Instant now) {
    Objects.requireNonNull(maturityPolicy, "Maturity policy cannot be null");
    Objects.requireNonNull(now, "Update time cannot be null");
    if (this.maturityPolicy != maturityPolicy) {
      this.maturityPolicy = maturityPolicy;
      this.updatedAt = now;
    }
  }

  public ProfileId getId() {
    return id;
  }

  public AccountId getAccountId() {
    return accountId;
  }

  public ProfileName getName() {
    return name;
  }

  public MaturityPolicy getMaturityPolicy() {
    return maturityPolicy;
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
    return other instanceof Profile profile && id.equals(profile.id);
  }

  @Override
  public int hashCode() {
    return id.hashCode();
  }
}
