package com.stream.forge.identity.api.response;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

class RegistrationResponseTest {

  @Test
  void serializesTheRegistrationMessage() throws Exception {
    var mapper = new ObjectMapper();
    var response = new RegistrationResponse("Registration complete");

    assertEquals(mapper.readTree("""
        {"message":"Registration complete"}
        """), mapper.valueToTree(response));
  }
}
