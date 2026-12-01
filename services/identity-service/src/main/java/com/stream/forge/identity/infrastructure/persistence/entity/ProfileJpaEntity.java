package com.stream.forge.identity.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import com.stream.forge.identity.domain.model.MaturityPolicy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "profiles", schema = "identity")
public class ProfileJpaEntity {

  @Id
  private UUID id;

  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Column(name = "display_name", nullable = false, length = 50)
  private String displayName;

  @Enumerated(EnumType.STRING)
  @Column(name = "maturity_policy", nullable = false, length = 20)
  private MaturityPolicy maturityPolicy;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version
  @Column(nullable = false)
  private Long version;

  protected ProfileJpaEntity() {
  }

  public ProfileJpaEntity(UUID id, UUID accountId, String displayName, MaturityPolicy maturityPolicy,
      Instant createdAt, Instant updatedAt) {
    this.id = id;
    this.accountId = accountId;
    this.displayName = displayName;
    this.maturityPolicy = maturityPolicy;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public void updateDetails(String displayName, MaturityPolicy maturityPolicy, Instant updatedAt) {
    this.displayName = displayName;
    this.maturityPolicy = maturityPolicy;
    this.updatedAt = updatedAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public String getDisplayName() {
    return displayName;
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
}
