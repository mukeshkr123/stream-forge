package com.stream.forge.identity.application.usecase;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.stream.forge.identity.application.exception.AccountNotActiveException;
import com.stream.forge.identity.application.exception.AccountNotFoundException;
import com.stream.forge.identity.application.exception.ProfileLimitReachedException;
import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.model.MaturityPolicy;
import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.repository.AccountRepository;
import com.stream.forge.identity.domain.repository.ProfileRepository;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.ProfileName;

@Service
public class CreateProfileUseCase {

  private static final int MAX_PROFILES = 5;

  private final AccountRepository accountRepository;
  private final ProfileRepository profileRepository;
  private final Clock clock;

  public CreateProfileUseCase(AccountRepository accountRepository, ProfileRepository profileRepository,
      Clock clock) {
    this.accountRepository = accountRepository;
    this.profileRepository = profileRepository;
    this.clock = clock;
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Profile execute(AccountId accountId, ProfileName name, MaturityPolicy maturityPolicy) {
    // The count must see inserts committed by the previous holder of the account lock.
    Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
    if (isolation != null && isolation != Isolation.READ_COMMITTED.value()) {
      throw new IllegalTransactionStateException("Profile creation requires READ_COMMITTED isolation");
    }

    Account account = accountRepository.findByIdForUpdate(accountId)
        .orElseThrow(() -> new AccountNotFoundException(accountId));

    if (!account.canCreateProfile()) {
      throw new AccountNotActiveException(account.getStatus());
    }

    if (profileRepository.countByAccountId(accountId) >= MAX_PROFILES) {
      throw new ProfileLimitReachedException(MAX_PROFILES);
    }

    return profileRepository.create(Profile.create(accountId, name, maturityPolicy, clock.instant()));
  }
}
