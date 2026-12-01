package domain.valueobject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.stream.forge.identity.domain.valueobject.EmailAddress;

class EmailAddressTest {

  @Test
  void shouldTrimAndLowercaseEmailAddress() {
    EmailAddress email = new EmailAddress("  VIEWER@Example.COM\t");

    assertEquals("viewer@example.com", email.value());
    assertEquals(new EmailAddress("viewer@example.com"), email);
  }

  @Test
  void shouldRejectNullEmailAddress() {
    assertThrows(NullPointerException.class, () -> new EmailAddress(null));
  }
}
