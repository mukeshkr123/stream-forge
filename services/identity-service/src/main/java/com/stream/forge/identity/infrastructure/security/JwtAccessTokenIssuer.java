package com.stream.forge.identity.infrastructure.security;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
public class JwtAccessTokenIssuer {

  private final JwtEncoder encoder;
  private final Clock clock;

  public JwtAccessTokenIssuer(
      JwtEncoder encoder,
      Clock clock) {
    this.encoder = encoder;
    this.clock = clock;
  }

  public String issue(
      UUID accountId,
      UUID sessionId,
      List<String> roles) {

    Instant now = clock.instant();

    JwtClaimsSet claims = JwtClaimsSet.builder()
        .issuer(TokenPolicy.ISSUER)
        .subject(accountId.toString())
        .audience(List.of(TokenPolicy.AUDIENCE))
        .issuedAt(now)
        .expiresAt(now.plus(TokenPolicy.ACCESS_TTL))
        .id(UUID.randomUUID().toString())
        .claim("sid", sessionId.toString())
        .claim("roles", List.copyOf(roles))
        .build();

    JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
        .keyId(TokenPolicy.KEY_ID)
        .type(TokenPolicy.TOKEN_TYPE)
        .build();

    return encoder.encode(
        JwtEncoderParameters.from(header, claims)).getTokenValue();
  }
}