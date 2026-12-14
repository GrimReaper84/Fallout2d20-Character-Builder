package de.fallout2d20.charbuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AppInfoTest {

  /** The build writes the Gradle version into a resource; a release version is numeric (MSI needs it). */
  @Test
  void versionComesFromTheBuild() {
    String version = AppInfo.version();
    assertTrue(version.matches("\\d+\\.\\d+\\.\\d+"), version);
  }

  /** The update check asks GitHub's API for the repository's latest release and falls back to its page. */
  @Test
  void releaseLinksFollowTheRepository() {
    assertEquals(AppInfo.REPOSITORY + "/releases/latest", AppInfo.LATEST_RELEASE_PAGE);
    assertEquals(AppInfo.REPOSITORY + "/issues", AppInfo.ISSUES_PAGE);
    assertEquals("https://api.github.com/repos/GrimReaper84/Fallout2d20-Character-Builder/releases/latest",
        AppInfo.LATEST_RELEASE_API);
  }
}
