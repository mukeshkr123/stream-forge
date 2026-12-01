package domain.valueobject;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.stream.forge.identity.domain.valueobject.AccountId;

public class AccountIdTest {

  @Test
  void shouldGenerateAccountId() {
    AccountId id = AccountId.generate();

    assertNotNull(id.value());
  }

  @Test
  void shouldRejectNullId() {
    assertThrows(
        NullPointerException.class,
        () -> new AccountId(null));
  }

  @Test
  void shouldBeEqualForSameUuid() {
    UUID uuid = UUID.randomUUID();

    assertEquals(
        new AccountId(uuid),
        new AccountId(uuid));
  }
}
