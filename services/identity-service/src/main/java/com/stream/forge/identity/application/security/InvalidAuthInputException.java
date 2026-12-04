package com.stream.forge.identity.application.security;

public class InvalidAuthInputException extends RuntimeException {

  public InvalidAuthInputException() {
    this(null);
  }

  public InvalidAuthInputException(Throwable cause) {
    super("Invalid authentication input", cause);
  }
}
