package com.stream.forge.identity.infrastructure.security;

import java.io.InputStream;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

@Configuration
public class JwtConfiguration {

  @Bean
  public RSAKey rsaKey(
      @Value("${identity.jwt.private-key}") Resource privateKeyResource,

      @Value("${identity.jwt.public-key}") Resource publicKeyResource

  ) throws Exception {

    RSAPrivateKey privateKey;
    RSAPublicKey publicKey;

    try (InputStream input = privateKeyResource.getInputStream()) {

      privateKey = RsaKeyConverters
          .pkcs8()
          .convert(input);
    }

    try (InputStream input = publicKeyResource.getInputStream()) {

      publicKey = RsaKeyConverters
          .x509()
          .convert(input);
    }

    if (!publicKey.getModulus()
        .equals(privateKey.getModulus())) {

      throw new IllegalStateException(
          "RSA keys do not match");
    }

    return new RSAKey.Builder(publicKey)
        .privateKey(privateKey)
        .keyID(TokenPolicy.KEY_ID)
        .build();
  }

  @Bean
  public JwtEncoder jwtEncoder(RSAKey rsaKey) {

    return new NimbusJwtEncoder(
        new ImmutableJWKSet<>(
            new JWKSet(rsaKey)));
  }

  @Bean
  public JwtDecoder jwtDecoder(RSAKey rsaKey, Clock clock) throws Exception {
    NimbusJwtDecoder decoder = NimbusJwtDecoder
        .withPublicKey(rsaKey.toRSAPublicKey())
        .signatureAlgorithm(SignatureAlgorithm.RS256)
        .validateType(false)
        .build();

    JwtTimestampValidator timestampValidator =
        new JwtTimestampValidator(TokenPolicy.CLOCK_SKEW);
    timestampValidator.setClock(clock);

    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            timestampValidator,
            new JwtIssuerValidator(TokenPolicy.ISSUER),
            new AccessTokenValidator(clock)));

    return decoder;
  }
}
