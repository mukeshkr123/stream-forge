package com.stream.forge.identity.domain.valueobject;

import java.util.Locale;
import java.util.Objects;

public record EmailAddress(String value) {

  public EmailAddress {
    Objects.requireNonNull(value, "Email cannot be null");

    value = value.strip().toLowerCase(Locale.ROOT);

    // TODO: Validate email length and supported format.
    // TODO: Reject blank and malformed email addresses.
  }
}