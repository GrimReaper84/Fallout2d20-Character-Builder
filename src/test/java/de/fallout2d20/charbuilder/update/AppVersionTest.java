package de.fallout2d20.charbuilder.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AppVersionTest {

  @Test
  void parsesWithAndWithoutV() {
    assertEquals(new AppVersion(1, 5, 0), AppVersion.parse("1.5.0"));
    assertEquals(new AppVersion(1, 5, 0), AppVersion.parse("v1.5.0"));
    assertEquals("1.5.0", new AppVersion(1, 5, 0).toString());
  }

  @Test
  void rejectsOtherFormats() {
    assertNull(AppVersion.parse("dev"));
    assertNull(AppVersion.parse("1.5"));
    assertNull(AppVersion.parse("v1.5.0-beta"));
    assertNull(AppVersion.parse(""));
  }

  @Test
  void comparesNumerically() {
    assertTrue(version("1.10.0").compareTo(version("1.9.0")) > 0);
    assertTrue(version("2.0.0").compareTo(version("1.99.99")) > 0);
    assertTrue(version("1.5.0").compareTo(version("1.5.1")) < 0);
    assertEquals(0, version("v1.5.0").compareTo(version("1.5.0")));
  }

  private static AppVersion version(String text) {
    AppVersion version = AppVersion.parse(text);
    assertTrue(version != null, text);
    return version;
  }
}
