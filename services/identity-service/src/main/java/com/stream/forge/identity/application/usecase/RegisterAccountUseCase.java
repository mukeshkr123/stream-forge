package com.stream.forge.identity.application.usecase;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.stream.forge.identity.application.security.InvalidAuthInputException;
import com.stream.forge.identity.application.security.PasswordPolicy;
import com.stream.forge.identity.domain.exception.DuplicateAccountEmailException;
import com.stream.forge.identity.domain.valueobject.EmailAddress;

@Service
public class RegisterAccountUseCase {

  private final PasswordPolicy passwordPolicy;
  private final PasswordEncoder passwordEncoder;
  private final CreateAccountUseCase createAccountUseCase;

  public RegisterAccountUseCase(PasswordPolicy passwordPolicy, PasswordEncoder passwordEncoder,
      CreateAccountUseCase createAccountUseCase) {
    this.passwordPolicy = passwordPolicy;
    this.passwordEncoder = passwordEncoder;
    this.createAccountUseCase = createAccountUseCase;
  }

  public void execute(String rawEmail, String rawPassword) {
    if (rawEmail == null) {
      throw new InvalidAuthInputException();
    }
    EmailAddress email = new EmailAddress(rawEmail);
    try {
      CreateAccountUseCase.validateEmail(email);
      passwordPolicy.validate(rawPassword);
    } catch (IllegalArgumentException exception) {
      throw new InvalidAuthInputException(exception);
    }

    // Hash before entering the account creation transaction.
    String encodedCredential = passwordEncoder.encode(rawPassword);
    try {
      createAccountUseCase.execute(email, encodedCredential);
    } catch (DuplicateAccountEmailException ignored) {
      // Complete registration the same way for new and existing email addresses.
    }
  }
}
