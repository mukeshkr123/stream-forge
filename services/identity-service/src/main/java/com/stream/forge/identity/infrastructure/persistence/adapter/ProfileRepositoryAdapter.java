package com.stream.forge.identity.infrastructure.persistence.adapter;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.repository.ProfileRepository;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.ProfileId;
import com.stream.forge.identity.infrastructure.persistence.entity.ProfileJpaEntity;
import com.stream.forge.identity.infrastructure.persistence.mapper.ProfileMapper;
import com.stream.forge.identity.infrastructure.persistence.repository.ProfileJpaRepository;

@Repository
@Transactional(readOnly = true)
public class ProfileRepositoryAdapter implements ProfileRepository {

  private final ProfileJpaRepository profiles;
  private final ProfileMapper mapper;

  public ProfileRepositoryAdapter(ProfileJpaRepository profiles, ProfileMapper mapper) {
    this.profiles = profiles;
    this.mapper = mapper;
  }

  @Override
  public Optional<Profile> findByAccountIdAndId(AccountId accountId, ProfileId profileId) {
    return profiles.findByAccountIdAndId(accountId.value(), mapper.toPersistenceId(profileId))
        .map(mapper::toDomain);
  }

  @Override
  public List<Profile> findAllByAccountId(AccountId accountId) {
    return profiles.findAllByAccountId(accountId.value()).stream()
        .map(mapper::toDomain)
        .toList();
  }

  @Override
  public long countByAccountId(AccountId accountId) {
    return profiles.countByAccountId(accountId.value());
  }

  @Override
  @Transactional
  public Profile create(Profile profile) {
    ProfileJpaEntity entity = mapper.toNewEntity(profile);
    return mapper.toDomain(profiles.saveAndFlush(entity));
  }

  @Override
  @Transactional
  public Profile update(Profile profile) {
    UUID id = mapper.toPersistenceId(profile.getId());
    ProfileJpaEntity entity = profiles.findByAccountIdAndId(profile.getAccountId().value(), id)
        .filter(current -> Objects.equals(current.getVersion(), profile.getVersion()))
        .orElseThrow(() -> new ObjectOptimisticLockingFailureException(ProfileJpaEntity.class, id));

    mapper.applyUpdate(profile, entity);
    profiles.flush();
    return mapper.toDomain(entity);
  }
}
