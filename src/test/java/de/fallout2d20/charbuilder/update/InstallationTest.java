package de.fallout2d20.charbuilder.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InstallationTest {

  @Test
  void readsTheOperatingSystem() {
    assertEquals(OperatingSystem.WINDOWS, Installation.of("Windows 11", "amd64", null).os());
    assertEquals(OperatingSystem.LINUX, Installation.of("Linux", "amd64", null).os());
    assertEquals(OperatingSystem.MAC, Installation.of("Mac OS X", "aarch64", null).os());
    assertEquals(OperatingSystem.OTHER, Installation.of("FreeBSD", "amd64", null).os());
  }

  @Test
  void readsTheArchitecture() {
    assertTrue(Installation.of("Windows 11", "amd64", null).isX64());
    assertTrue(Installation.of("Mac OS X", "x86_64", null).isX64());
    assertTrue(Installation.of("Mac OS X", "aarch64", null).isArm64());
    assertFalse(Installation.of("Linux", "aarch64", null).isX64());
  }

  /** The jpackage launcher of the installers sets the app path; the zip's start script does not. */
  @Test
  void installedWhenTheJpackageLauncherStartedIt() {
    assertTrue(Installation.of("Windows 11", "amd64",
        "C:\\Users\\x\\AppData\\Local\\Fallout2d20CharacterBuilder\\Fallout2d20CharacterBuilder.exe").installed());
    assertFalse(Installation.of("Linux", "amd64", null).installed());
    assertFalse(Installation.of("Linux", "amd64", " ").installed());
  }
}
