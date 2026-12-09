package de.fallout2d20.charbuilder.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import de.fallout2d20.charbuilder.update.AppVersion;
import de.fallout2d20.charbuilder.update.CheckFailed;
import de.fallout2d20.charbuilder.update.ReleaseChoice;
import de.fallout2d20.charbuilder.update.ReleaseFile;
import de.fallout2d20.charbuilder.update.UpdateAvailable;
import de.fallout2d20.charbuilder.update.UpdateCheckResult;
import org.junit.jupiter.api.Test;

class BetaUpdateMenuTest {

  private static final ReleaseFile ZIP = new ReleaseFile("app-1.6.0-linux.zip",
      "https://example.invalid/app-1.6.0-linux.zip", 42, "a".repeat(64));

  @Test
  void wrongChecksumsKeepEverythingButTheChecksum() {
    UpdateAvailable available = new UpdateAvailable(new AppVersion(0, 0, 1), new AppVersion(1, 6, 0),
        "https://example.invalid/page", new ReleaseChoice(null, ZIP, false));

    UpdateAvailable broken = (UpdateAvailable) BetaUpdateMenu.wrongChecksums(available);

    assertEquals(available.current(), broken.current());
    assertEquals(available.latest(), broken.latest());
    assertEquals(available.pageUrl(), broken.pageUrl());
    assertNull(broken.download().installer());
    assertEquals(new ReleaseFile(ZIP.name(), ZIP.url(), ZIP.size(), BetaUpdateMenu.WRONG_SHA256),
        broken.download().portable());
    assertEquals(false, broken.download().installed());
  }

  @Test
  void otherResultsStayAsTheyAre() {
    UpdateCheckResult failed = new CheckFailed("offline");

    assertSame(failed, BetaUpdateMenu.wrongChecksums(failed));
  }
}
