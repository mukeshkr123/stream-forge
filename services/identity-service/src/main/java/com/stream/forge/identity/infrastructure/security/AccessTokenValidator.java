package com.stream.forge.identity.infrastructure.security;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class AccessTokenValidator implements OAuth2TokenValidator<Jwt> {

  private static final Set<String> ALLOWED_ROLES =
      Set.of("MEMBER", "CONTENT_ADMIN", "OPERATOR");

  private final Clock clock;

  public AccessTokenValidator(Clock clock) {
    this.clock = clock;
  }

  @Override
  public OAuth2TokenValidatorResult validate(Jwt jwt) {
    Instant now = clock.instant();
    Instant expiry = jwt.getExpiresAt();
    Instant issuedAt = jwt.getIssuedAt();

    Object roles = jwt.getClaims().get("roles");
    boolean validRoles = roles instanceof List<?> list
        && list.stream().allMatch(role ->
            role instanceof String text && ALLOWED_ROLES.contains(text));

    boolean valid = TokenPolicy.TOKEN_TYPE.equals(jwt.getHeaders().get("typ"))
        && TokenPolicy.KEY_ID.equals(jwt.getHeaders().get("kid"))
        && jwt.getAudience() != null
        && jwt.getAudience().contains(TokenPolicy.AUDIENCE)
        && expiry != null
        && issuedAt != null
        && expiry.isAfter(issuedAt)
        && !expiry.isAfter(issuedAt.plus(TokenPolicy.ACCESS_TTL))
        && now.isBefore(expiry.plus(TokenPolicy.CLOCK_SKEW))
        && !issuedAt.isAfter(now.plus(TokenPolicy.CLOCK_SKEW))
        && isUuid(jwt.getSubject())
        && isUuid(jwt.getClaims().get("sid"))
        && isUuid(jwt.getId())
        && validRoles;

    if (!valid) {
      return OAuth2TokenValidatorResult.failure(
          new OAuth2Error("invalid_token", "Invalid access token", null));
    }

    return OAuth2TokenValidatorResult.success();
  }

  private boolean isUuid(Object value) {
    if (!(value instanceof String text)) {
      return false;
    }

    try {
      return UUID.fromString(text).toString().equals(text);
    } catch (IllegalArgumentException ex) {
      return false;
    }
  }
}
