package com.stream.forge.identity.infrastructure.security;

import java.time.Duration;

public final class TokenPolicy {

  public static final String ISSUER = "streamforge-identity";

  public static final String AUDIENCE = "streamforge-api";

  public static final String KEY_ID = "identity-key-01";

  public static final String TOKEN_TYPE = "at+jwt";

  public static final Duration ACCESS_TTL = Duration.ofMinutes(10);

  public static final Duration REFRESH_IDLE_TTL = Duration.ofDays(7);

  public static final Duration SESSION_TTL = Duration.ofDays(30);

  public static final Duration CLOCK_SKEW = Duration.ofSeconds(30);

  private TokenPolicy() {
  }
}