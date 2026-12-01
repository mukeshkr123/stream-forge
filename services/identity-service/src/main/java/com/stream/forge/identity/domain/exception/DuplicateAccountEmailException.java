package com.stream.forge.identity.domain.exception;

public class DuplicateAccountEmailException extends RuntimeException {

  public DuplicateAccountEmailException(Throwable cause) {
    super("An account already exists with this email address", cause);
  }
}
