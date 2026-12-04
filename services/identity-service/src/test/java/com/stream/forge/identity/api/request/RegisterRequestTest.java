package com.stream.forge.identity.api.request;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

class RegisterRequestTest {

  private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();

  @AfterAll
  static void closeValidatorFactory() {
    VALIDATOR_FACTORY.close();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = " \t")
  void rejectsMissingOrBlankEmail(String email) {
    assertEquals(Set.of("email"), invalidFields(new RegisterRequest(email, "sample-password")));
  }

  @Test
  void rejectsMissingPassword() {
    assertEquals(Set.of("password"), invalidFields(new RegisterRequest("user@example.com", null)));
  }

  @Test
  void acceptsValuesAtTheMaximumLengths() {
    assertTrue(invalidFields(new RegisterRequest("a".repeat(320), "p".repeat(256))).isEmpty());
  }

  @Test
  void rejectsValuesAboveTheMaximumLengths() {
    assertEquals(Set.of("email", "password"),
        invalidFields(new RegisterRequest("a".repeat(321), "p".repeat(257))));
  }

  @Test
  void redactsEmailAndPasswordFromItsStringRepresentation() {
    var request = new RegisterRequest("user@example.com", "sample-password");

    assertEquals("RegisterRequest[credentials=REDACTED]", request.toString());
  }

  private static Set<String> invalidFields(RegisterRequest request) {
    return VALIDATOR_FACTORY.getValidator().validate(request).stream()
        .map(violation -> violation.getPropertyPath().toString())
        .collect(Collectors.toSet());
  }
}
