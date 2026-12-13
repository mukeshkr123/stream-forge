package com.stream.forge.identity.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

class JwtAccessTokenIssuerTest {

  private JwtAccessTokenIssuer issuer;
  private JwtDecoder decoder;

  @BeforeEach
  void setUp() throws Exception {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    KeyPair keyPair = generator.generateKeyPair();

    RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
        .privateKey((RSAPrivateKey) keyPair.getPrivate())
        .keyID(TokenPolicy.KEY_ID)
        .build();

    JwtEncoder encoder = new NimbusJwtEncoder(
        new ImmutableJWKSet<>(new JWKSet(rsaKey)));
    Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    issuer = new JwtAccessTokenIssuer(encoder, clock);
    NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair.getPublic())
        .validateType(false)
        .build();
    JwtTimestampValidator timestampValidator =
        new JwtTimestampValidator(TokenPolicy.CLOCK_SKEW);
    timestampValidator.setClock(clock);
    nimbusDecoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            timestampValidator,
            new JwtIssuerValidator(TokenPolicy.ISSUER),
            new AccessTokenValidator(clock)));
    decoder = nimbusDecoder;
  }

  @Test
  void shouldIssueValidAccessToken() {
    UUID accountId = UUID.randomUUID();
    UUID sessionId = UUID.randomUUID();

    String token = issuer.issue(accountId, sessionId, List.of("MEMBER"));

    Jwt jwt = decoder.decode(token);

    assertEquals(accountId.toString(), jwt.getSubject());
    assertEquals(sessionId.toString(), jwt.getClaimAsString("sid"));
    assertEquals(List.of("MEMBER"), jwt.getClaimAsStringList("roles"));
  }
}
