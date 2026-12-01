package com.stream.forge.identity.domain.valueobject;

public record ProfileName(String value) {

  // TODO: Reject null.
  // TODO: Remove leading and trailing whitespace.
  // TODO: Reject blank names.
  // TODO: Enforce maximum 50 Unicode code points.

}