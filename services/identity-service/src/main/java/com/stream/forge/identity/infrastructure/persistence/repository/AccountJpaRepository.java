package com.stream.forge.identity.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.stream.forge.identity.infrastructure.persistence.entity.AccountJpaEntity;

import jakarta.persistence.LockModeType;

public interface AccountJpaRepository extends JpaRepository<AccountJpaEntity, UUID> {

  Optional<AccountJpaEntity> findByCanonicalEmail(String canonicalEmail);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from AccountJpaEntity a where a.id = :id")
  Optional<AccountJpaEntity> findByIdForUpdate(@Param("id") UUID id);
}
