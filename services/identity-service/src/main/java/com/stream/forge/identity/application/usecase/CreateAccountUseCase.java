package com.stream.forge.identity.application.usecase;

import java.time.Clock;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.stream.forge.identity.domain.model.Account;
import com.stream.forge.identity.domain.model.MaturityPolicy;
import com.stream.forge.identity.domain.repository.AccountRepository;
import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.domain.valueobject.ProfileName;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class CreateAccountUseCase {

  private static final int MAX_EMAIL_LENGTH = 254;
  private static final Pattern EMAIL_FORMAT = Pattern.compile(
      "[^\\s@.]+(?:\\.[^\\s@.]+)*@[\\p{L}\\p{N}-]+(?:\\.[\\p{L}\\p{N}-]+)*",
      Pattern.UNICODE_CHARACTER_CLASS);

  private final AccountRepository accountRepository;
  private final CreateProfileUseCase createProfile;
  private final Clock clock;

  public CreateAccountUseCase(AccountRepository accountRepository, CreateProfileUseCase createProfile,
      Clock clock) {
    this.accountRepository = accountRepository;
    this.createProfile = createProfile;
    this.clock = clock;
  }

  public Account execute(EmailAddress emailAddress, String encodedCredential) {
    return execute(emailAddress, encodedCredential, Optional.empty());
  }

  public Account execute(EmailAddress emailAddress, String encodedCredential,
      Optional<InitialProfile> initialProfile) {
    validateAccountData(emailAddress, encodedCredential);
    Account account = accountRepository.create(Account.create(emailAddress, clock.instant()),
        encodedCredential);

    initialProfile.ifPresent(profile ->
        createProfile.execute(account.getAccountId(), profile.name(), profile.maturityPolicy()));

    return account;
  }

  public record InitialProfile(ProfileName name, MaturityPolicy maturityPolicy) {
  }

  private static void validateAccountData(EmailAddress emailAddress, String encodedCredential) {
    validateEmail(emailAddress);

    if (encodedCredential == null || encodedCredential.isBlank()) {
      throw new IllegalArgumentException("An encoded credential is required");
    }
  }

  static void validateEmail(EmailAddress emailAddress) {
    if (emailAddress == null || !EMAIL_FORMAT.matcher(emailAddress.value()).matches()
        || emailAddress.value().codePointCount(0, emailAddress.value().length()) > MAX_EMAIL_LENGTH) {
      throw new IllegalArgumentException("A valid email address of at most 254 characters is required");
    }
  }
}
