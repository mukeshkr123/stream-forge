package com.stream.forge.identity.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import com.stream.forge.identity.domain.model.AccountStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "accounts", schema = "identity")
public class AccountJpaEntity {

  @Id
  private UUID id;

  @Column(name = "canonical_email", nullable = false, length = 254)
  private String canonicalEmail;

  @Column(name = "password_hash", nullable = false, columnDefinition = "text")
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AccountStatus status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version
  @Column(nullable = false)
  private Long version;

  protected AccountJpaEntity() {
  }

  public AccountJpaEntity(UUID id, String canonicalEmail, String passwordHash,
      AccountStatus status, Instant createdAt, Instant updatedAt) {
    this.id = id;
    this.canonicalEmail = canonicalEmail;
    this.passwordHash = passwordHash;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public void updateStatus(AccountStatus status, Instant updatedAt) {
    this.status = status;
    this.updatedAt = updatedAt;
  }

  public UUID getId() {
    return id;
  }

  public String getCanonicalEmail() {
    return canonicalEmail;
  }

  public String getPasswordHash() {
    return passwordHash;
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
}
