package com.stream.forge.identity.application.security;

import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {

  private static final int MIN_LENGTH = 15;
  private static final int MAX_LENGTH = 128;
  private static final int MAX_BYTES = 512;

  public void validate(String password) {
    if (password == null) {
      throw new IllegalArgumentException("Invalid password");
    }

    int length = password.codePointCount(0, password.length());

    if (length < MIN_LENGTH || length > MAX_LENGTH) {
      throw new IllegalArgumentException("Password must contain 15 to 128 characters");
    }

    if (hasInvalidEncoding(password)) {
      throw new IllegalArgumentException("Invalid password");
    }
  }

  public void validateForVerification(String password) {
    if (password == null || password.codePointCount(0, password.length()) > MAX_LENGTH
        || hasInvalidEncoding(password)) {
      throw new IllegalArgumentException("Invalid password input");
    }
  }

  private static boolean hasInvalidEncoding(String password) {
    return password.codePoints().anyMatch(cp -> cp >= 0xD800 && cp <= 0xDFFF)
        || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
  }
}
