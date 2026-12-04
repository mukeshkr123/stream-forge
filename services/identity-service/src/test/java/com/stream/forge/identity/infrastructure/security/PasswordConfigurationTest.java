package com.stream.forge.identity.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(PasswordConfiguration.class)
class PasswordConfigurationTest {

  private static final String PASSWORD = "a sample password for testing";

  @Autowired
  private PasswordEncoder encoder;

  @Test
  void encodesWithTheConfiguredArgon2idParameters() {
    String[] fields = encoder.encode(PASSWORD).split("\\$");

    assertEquals(6, fields.length);
    assertEquals("{argon2id}", fields[0]);
    assertEquals("argon2id", fields[1]);
    assertEquals("m=19456,t=2,p=1", fields[3]);
    assertEquals(16, Base64.getDecoder().decode(fields[4]).length);
    assertEquals(32, Base64.getDecoder().decode(fields[5]).length);
  }

  @Test
  void verifiesTheOriginalPasswordAndRejectsAnIncorrectPassword() {
    String hash = encoder.encode(PASSWORD);

    assertTrue(encoder.matches(PASSWORD, hash));
    assertFalse(encoder.matches("a different password", hash));
  }

  @Test
  void producesDifferentHashesForTheSamePassword() {
    assertNotEquals(encoder.encode(PASSWORD), encoder.encode(PASSWORD));
  }
}
