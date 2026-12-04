package com.stream.forge.identity.application.usecase;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.stream.forge.identity.application.security.InvalidAuthInputException;
import com.stream.forge.identity.application.security.PasswordPolicy;
import com.stream.forge.identity.domain.valueobject.EmailAddress;

@Service
public class VerifyCredentialsUseCase {

  private final AuthenticationManager authenticationManager;
  private final PasswordPolicy passwordPolicy;

  public VerifyCredentialsUseCase(AuthenticationManager authenticationManager, PasswordPolicy passwordPolicy) {
    this.authenticationManager = authenticationManager;
    this.passwordPolicy = passwordPolicy;
  }

  public Authentication execute(String rawEmail, String rawPassword) {
    if (rawEmail == null) {
      throw new InvalidAuthInputException();
    }
    EmailAddress email = new EmailAddress(rawEmail);
    try {
      passwordPolicy.validateForVerification(rawPassword);
    } catch (IllegalArgumentException exception) {
      throw new InvalidAuthInputException(exception);
    }

    Authentication request = UsernamePasswordAuthenticationToken.unauthenticated(email.value(), rawPassword);
    return authenticationManager.authenticate(request);
  }
}
