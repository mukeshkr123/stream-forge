package com.stream.forge.identity.api.request;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;

class LoginRequestTest {

  @Test
  void requiresAnEmailAndPasswordAndEnforcesTheMaximumLengths() {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var validator = factory.getValidator();

      assertEquals(2, validator.validate(new LoginRequest(" ", null)).size());
      assertEquals(2, validator.validate(new LoginRequest("a".repeat(321), "p".repeat(257))).size());
      assertTrue(validator.validate(new LoginRequest("a".repeat(320), "p".repeat(256))).isEmpty());
    }
  }

  @Test
  void redactsCredentialsFromItsStringRepresentation() {
    var request = new LoginRequest("user@example.test", "sample-password");

    assertEquals("LoginRequest[credentials=REDACTED]", request.toString());
  }
}
