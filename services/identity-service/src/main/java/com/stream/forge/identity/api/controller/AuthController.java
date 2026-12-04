package com.stream.forge.identity.api.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stream.forge.identity.api.request.LoginRequest;
import com.stream.forge.identity.api.request.RegisterRequest;
import com.stream.forge.identity.api.response.RegistrationResponse;
import com.stream.forge.identity.application.usecase.RegisterAccountUseCase;
import com.stream.forge.identity.application.usecase.VerifyCredentialsUseCase;

import jakarta.validation.Valid;

@RestController
@Profile({"local", "test"})
@RequestMapping("/api/v1/auth")
public class AuthController {

  private final RegisterAccountUseCase registerAccountUseCase;
  private final VerifyCredentialsUseCase verifyCredentialsUseCase;

  public AuthController(RegisterAccountUseCase registerAccountUseCase,
      VerifyCredentialsUseCase verifyCredentialsUseCase) {
    this.registerAccountUseCase = registerAccountUseCase;
    this.verifyCredentialsUseCase = verifyCredentialsUseCase;
  }

  @PostMapping(value = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegisterRequest request) {
    registerAccountUseCase.execute(request.email(), request.password());

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new RegistrationResponse("Registration request processed."));
  }

  @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> login(@Valid @RequestBody LoginRequest request) {
    verifyCredentialsUseCase.execute(request.email(), request.password());

    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }
}
