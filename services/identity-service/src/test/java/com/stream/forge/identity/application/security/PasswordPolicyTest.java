package com.stream.forge.identity.application.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {

  private static final String FOUR_BYTE_CHARACTER = "\uD83D\uDE00";

  private final PasswordPolicy policy = new PasswordPolicy();

  @ParameterizedTest
  @ValueSource(ints = {15, 128})
  void acceptsLengthBoundariesInUnicodeCodePoints(int length) {
    assertDoesNotThrow(() -> policy.validate(FOUR_BYTE_CHARACTER.repeat(length)));
  }

  @ParameterizedTest
  @ValueSource(ints = {14, 129})
  void rejectsPasswordsOutsideTheCodePointLimits(int length) {
    assertThrows(IllegalArgumentException.class,
        () -> policy.validate(FOUR_BYTE_CHARACTER.repeat(length)));
  }

  @Test
  void rejectsNullPasswords() {
    assertThrows(IllegalArgumentException.class, () -> policy.validate(null));
  }

  @ParameterizedTest
  @ValueSource(ints = {0xD800, 0xDC00})
  void rejectsUnpairedSurrogates(int surrogate) {
    String password = "a".repeat(14) + (char) surrogate;

    assertThrows(IllegalArgumentException.class, () -> policy.validate(password));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 14, 128})
  void verificationAcceptsPasswordsWithinTheMaximumEvenBelowTheRegistrationMinimum(int length) {
    assertDoesNotThrow(() -> policy.validateForVerification(FOUR_BYTE_CHARACTER.repeat(length)));
  }

  @Test
  void verificationRejectsNullOversizedAndMalformedPasswords() {
    assertThrows(IllegalArgumentException.class, () -> policy.validateForVerification(null));
    assertThrows(IllegalArgumentException.class,
        () -> policy.validateForVerification(FOUR_BYTE_CHARACTER.repeat(129)));
    assertThrows(IllegalArgumentException.class,
        () -> policy.validateForVerification(String.valueOf((char) 0xD800)));
  }
}
