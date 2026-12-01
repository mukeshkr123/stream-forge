package com.stream.forge.identity.domain.repository;

import java.util.List;
import java.util.Optional;

import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.ProfileId;

public interface ProfileRepository {

  Optional<Profile> findByAccountIdAndId(
      AccountId accountId,
      ProfileId profileId);

  List<Profile> findAllByAccountId(AccountId accountId);

  long countByAccountId(AccountId accountId);

  Profile create(Profile profile);

  Profile update(Profile profile);
}