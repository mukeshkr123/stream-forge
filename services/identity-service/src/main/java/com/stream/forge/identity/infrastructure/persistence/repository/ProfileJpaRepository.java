package com.stream.forge.identity.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.stream.forge.identity.infrastructure.persistence.entity.ProfileJpaEntity;

public interface ProfileJpaRepository extends JpaRepository<ProfileJpaEntity, UUID> {

  Optional<ProfileJpaEntity> findByAccountIdAndId(UUID accountId, UUID id);

  List<ProfileJpaEntity> findAllByAccountId(UUID accountId);

  long countByAccountId(UUID accountId);
}
