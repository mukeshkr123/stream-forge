package com.stream.forge.identity.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

    @NotBlank
    @Size(max = 320)
    String email,

    @NotNull
    @Size(max = 256)
    String password) {

  @Override
  public String toString() {
    return "RegisterRequest[credentials=REDACTED]";
  }
}
