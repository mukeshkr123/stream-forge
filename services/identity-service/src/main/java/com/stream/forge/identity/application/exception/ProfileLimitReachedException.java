package com.stream.forge.identity.application.exception;

public class ProfileLimitReachedException extends RuntimeException {

  public ProfileLimitReachedException(int limit) {
    super("An account cannot have more than " + limit + " profiles");
  }
}
