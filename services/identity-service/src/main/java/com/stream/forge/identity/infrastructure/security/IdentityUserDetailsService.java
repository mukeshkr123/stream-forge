package com.stream.forge.identity.infrastructure.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.stream.forge.identity.domain.valueobject.EmailAddress;
import com.stream.forge.identity.infrastructure.persistence.repository.AccountJpaRepository;

@Service
public class IdentityUserDetailsService implements UserDetailsService {

  private final AccountJpaRepository repository;

  public IdentityUserDetailsService(AccountJpaRepository repository) {
    this.repository = repository;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String username) {
    EmailAddress email = new EmailAddress(username);
    var account = repository.findByCanonicalEmail(email.value())
        .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));

    return new IdentityPrincipal(account.getId(), account.getCanonicalEmail(), account.getPasswordHash(),
        account.getStatus());
  }
}
