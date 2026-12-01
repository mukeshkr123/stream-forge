package com.stream.forge.identity.infrastructure.persistence.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.ProfileId;
import com.stream.forge.identity.domain.valueobject.ProfileName;
import com.stream.forge.identity.infrastructure.persistence.entity.ProfileJpaEntity;

@Component
public class ProfileMapper {

  public Profile toDomain(ProfileJpaEntity entity) {
    return Profile.rehydrate(new ProfileId(entity.getId().toString()), new AccountId(entity.getAccountId()),
        new ProfileName(entity.getDisplayName()), entity.getMaturityPolicy(), entity.getCreatedAt(),
        entity.getUpdatedAt(), entity.getVersion());
  }

  public ProfileJpaEntity toNewEntity(Profile profile) {
    if (profile.getVersion() != null) {
      throw new IllegalArgumentException("A new profile must have no persistence version");
    }

    return new ProfileJpaEntity(toPersistenceId(profile.getId()), profile.getAccountId().value(),
        profile.getName().value(), profile.getMaturityPolicy(), profile.getCreatedAt(), profile.getUpdatedAt());
  }

  public void applyUpdate(Profile profile, ProfileJpaEntity entity) {
    entity.updateDetails(profile.getName().value(), profile.getMaturityPolicy(), profile.getUpdatedAt());
  }

  public UUID toPersistenceId(ProfileId id) {
    return UUID.fromString(id.value());
  }
}
