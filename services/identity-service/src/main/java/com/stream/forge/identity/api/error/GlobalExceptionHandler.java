package com.stream.forge.identity.api.error;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.stream.forge.identity.application.security.InvalidAuthInputException;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler({InvalidAuthInputException.class, MethodArgumentNotValidException.class,
      HttpMessageNotReadableException.class})
  public ResponseEntity<Map<String, String>> handleValidation() {
    return ResponseEntity.badRequest().body(Map.of("code", "VALIDATION_ERROR", "message", "Invalid request"));
  }

  @ExceptionHandler({BadCredentialsException.class, UsernameNotFoundException.class, AccountStatusException.class})
  public ResponseEntity<Map<String, String>> handleAuthentication() {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(Map.of("code", "INVALID_CREDENTIALS", "message", "Invalid credentials"));
  }

  @ExceptionHandler(AuthenticationServiceException.class)
  public ResponseEntity<Map<String, String>> handleAuthenticationUnavailable() {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(Map.of("code", "SERVICE_UNAVAILABLE", "message", "Authentication temporarily unavailable"));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, String>> handleUnexpectedError(Exception exception) {
    if (exception instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
      return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders())
          .body(Map.of("code", "REQUEST_ERROR", "message", "Invalid request"));
    }

    return ResponseEntity.internalServerError()
        .body(Map.of("code", "INTERNAL_ERROR", "message", "An unexpected error occurred"));
  }
}
