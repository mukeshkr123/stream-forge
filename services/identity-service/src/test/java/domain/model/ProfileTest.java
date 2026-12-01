package domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.stream.forge.identity.domain.model.MaturityPolicy;
import com.stream.forge.identity.domain.model.Profile;
import com.stream.forge.identity.domain.valueobject.AccountId;
import com.stream.forge.identity.domain.valueobject.ProfileId;
import com.stream.forge.identity.domain.valueobject.ProfileName;

class ProfileTest {

  private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");
  private static final AccountId ACCOUNT_ID =
      new AccountId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
  private static final ProfileId PROFILE_ID = new ProfileId("profile-1");
  private static final ProfileName NAME = new ProfileName("Viewer");

  @Test
  void shouldCreateProfileForItsAccountWithNoStoredVersion() {
    Profile profile = Profile.create(ACCOUNT_ID, NAME, MaturityPolicy.TEEN, CREATED_AT);

    assertNotNull(profile.getId());
    assertNotNull(profile.getId().value());
    assertEquals(ACCOUNT_ID, profile.getAccountId());
    assertEquals(NAME, profile.getName());
    assertEquals(MaturityPolicy.TEEN, profile.getMaturityPolicy());
    assertEquals(CREATED_AT, profile.getCreatedAt());
    assertEquals(CREATED_AT, profile.getUpdatedAt());
    assertNull(profile.getVersion());
  }

  @Test
  void shouldRestoreStoredProfileState() {
    Instant updatedAt = CREATED_AT.plusSeconds(60);
    Profile profile = Profile.rehydrate(PROFILE_ID, ACCOUNT_ID, NAME,
        MaturityPolicy.KIDS, CREATED_AT, updatedAt, 4L);

    assertEquals(PROFILE_ID, profile.getId());
    assertEquals(ACCOUNT_ID, profile.getAccountId());
    assertEquals(NAME, profile.getName());
    assertEquals(MaturityPolicy.KIDS, profile.getMaturityPolicy());
    assertEquals(CREATED_AT, profile.getCreatedAt());
    assertEquals(updatedAt, profile.getUpdatedAt());
    assertEquals(4L, profile.getVersion());
  }

  @Test
  void shouldUpdateNameAndTimestamp() {
    Profile profile = Profile.create(ACCOUNT_ID, NAME, MaturityPolicy.TEEN, CREATED_AT);
    ProfileName newName = new ProfileName("New name");
    Instant renamedAt = CREATED_AT.plusSeconds(60);

    profile.rename(newName, renamedAt);

    assertEquals(newName, profile.getName());
    assertEquals(renamedAt, profile.getUpdatedAt());
  }

  @Test
  void shouldUpdateMaturityPolicyAndTimestamp() {
    Profile profile = Profile.create(ACCOUNT_ID, NAME, MaturityPolicy.TEEN, CREATED_AT);
    Instant changedAt = CREATED_AT.plusSeconds(60);

    profile.changeMaturityPolicy(MaturityPolicy.KIDS, changedAt);

    assertEquals(MaturityPolicy.KIDS, profile.getMaturityPolicy());
    assertEquals(changedAt, profile.getUpdatedAt());
  }

  @Test
  void shouldKeepTimestampWhenApplyingTheSameNameOrPolicy() {
    Profile profile = Profile.create(ACCOUNT_ID, NAME, MaturityPolicy.TEEN, CREATED_AT);
    Instant later = CREATED_AT.plusSeconds(60);

    profile.rename(new ProfileName(NAME.value()), later);
    assertEquals(CREATED_AT, profile.getUpdatedAt());

    profile.changeMaturityPolicy(MaturityPolicy.TEEN, later);
    assertEquals(CREATED_AT, profile.getUpdatedAt());
  }

  @Test
  void shouldRejectNullNameAndMaturityPolicy() {
    Profile profile = Profile.create(ACCOUNT_ID, NAME, MaturityPolicy.TEEN, CREATED_AT);
    Instant later = CREATED_AT.plusSeconds(60);

    assertThrows(NullPointerException.class, () -> profile.rename(null, later));
    assertThrows(NullPointerException.class, () -> profile.changeMaturityPolicy(null, later));
    assertEquals(NAME, profile.getName());
    assertEquals(MaturityPolicy.TEEN, profile.getMaturityPolicy());
    assertEquals(CREATED_AT, profile.getUpdatedAt());
  }

  @Test
  void shouldCompareProfilesById() {
    Profile first = Profile.rehydrate(PROFILE_ID, ACCOUNT_ID, NAME,
        MaturityPolicy.TEEN, CREATED_AT, CREATED_AT, 1L);
    Profile sameId = Profile.rehydrate(PROFILE_ID, ACCOUNT_ID, new ProfileName("Renamed"),
        MaturityPolicy.KIDS, CREATED_AT, CREATED_AT.plusSeconds(60), 2L);
    Profile differentProfile = Profile.rehydrate(new ProfileId("profile-2"), ACCOUNT_ID, NAME,
        MaturityPolicy.TEEN, CREATED_AT, CREATED_AT, 1L);

    assertEquals(first, sameId);
    assertEquals(first.hashCode(), sameId.hashCode());
    assertNotEquals(first, differentProfile);
  }
}
