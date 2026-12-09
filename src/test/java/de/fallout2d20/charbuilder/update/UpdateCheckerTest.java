package de.fallout2d20.charbuilder.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.fallout2d20.charbuilder.AppInfo;
import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

class UpdateCheckerTest {

  private static final Installation LINUX = Installation.of("Linux", "amd64", null);
  private static final String PAGE =
      "https://github.com/GrimReaper84/Fallout2d20-Character-Builder/releases/tag/v1.6.0";

  /** The two fields the check reads, as GitHub's latest-release answer carries them among many others. */
  private static String release(String tag) {
    return "{\"tag_name\": \"" + tag + "\", \"html_url\": \"" + PAGE + "\", \"draft\": false}";
  }

  @Test
  void newerReleaseIsAvailable() {
    UpdateAvailable result = assertInstanceOf(UpdateAvailable.class,
        UpdateChecker.evaluate("1.5.0", release("v1.6.0"), LINUX));
    assertEquals(new AppVersion(1, 5, 0), result.current());
    assertEquals(new AppVersion(1, 6, 0), result.latest());
    assertEquals(PAGE, result.pageUrl());
  }

  @Test
  void sameOrOlderReleaseIsUpToDate() {
    assertEquals(new UpToDate(new AppVersion(1, 5, 0)), UpdateChecker.evaluate("1.5.0", release("v1.5.0"), LINUX));
    assertEquals(new UpToDate(new AppVersion(1, 5, 0)), UpdateChecker.evaluate("1.5.0", release("v1.4.0"), LINUX));
  }

  @Test
  void devBuildIsUnknown() {
    assertEquals(new UnknownVersion("dev", "v1.6.0", PAGE), UpdateChecker.evaluate("dev", release("v1.6.0"), LINUX));
  }

  @Test
  void missingPageFallsBackToLatestRelease() {
    UpdateAvailable result = assertInstanceOf(UpdateAvailable.class,
        UpdateChecker.evaluate("1.5.0", "{\"tag_name\": \"v1.6.0\"}", LINUX));
    assertEquals(AppInfo.LATEST_RELEASE_PAGE, result.pageUrl());
  }

  @Test
  void foreignPageFallsBackToLatestRelease() {
    UpdateAvailable result = assertInstanceOf(UpdateAvailable.class,
        UpdateChecker.evaluate("1.5.0", "{\"tag_name\": \"v1.6.0\", \"html_url\": \"https://example.com/x\"}", LINUX));
    assertEquals(AppInfo.LATEST_RELEASE_PAGE, result.pageUrl());
  }

  @Test
  void brokenAnswerFails() {
    assertInstanceOf(CheckFailed.class, UpdateChecker.evaluate("1.5.0", "not json", LINUX));
    assertInstanceOf(CheckFailed.class, UpdateChecker.evaluate("1.5.0", "{\"name\": \"1.6.0\"}", LINUX));
    assertInstanceOf(CheckFailed.class, UpdateChecker.evaluate("1.5.0", "", LINUX));
  }

  @Test
  void onlyStatus200CarriesARelease() {
    assertEquals(new UpToDate(new AppVersion(1, 5, 0)), UpdateChecker.evaluate("1.5.0", 200, release("v1.5.0"), LINUX));
    for (int status : new int[] {403, 404, 429, 500}) {
      CheckFailed failed = assertInstanceOf(CheckFailed.class, UpdateChecker.evaluate("1.5.0", status, "", LINUX));
      assertTrue(failed.reason().contains(String.valueOf(status)), failed.reason());
    }
  }

  /** A version a header can not carry fails while building the request, before anything is sent. */
  @Test
  void unsendableRequestFailsAtOnce() {
    CompletableFuture<UpdateCheckResult> check = UpdateChecker.check("1.5.0\nInjected: header");
    assertTrue(check.isDone());
    assertInstanceOf(CheckFailed.class, check.join());
  }

  @Test
  void requestErrorsBecomeFailures() {
    CheckFailed timeout = assertInstanceOf(CheckFailed.class,
        UpdateChecker.failure(new CompletionException(new HttpTimeoutException("timed out"))));
    assertTrue(timeout.reason().contains("10 seconds"), timeout.reason());
    CheckFailed offline = assertInstanceOf(CheckFailed.class,
        UpdateChecker.failure(new CompletionException(new ConnectException())));
    assertTrue(offline.reason().contains("online"), offline.reason());
    assertInstanceOf(CheckFailed.class, UpdateChecker.failure(new IllegalStateException("boom")));
  }

  @Test
  void newerReleaseOffersTheFilesOfThePlatform() {
    String json = "{\"tag_name\": \"v1.6.0\", \"html_url\": \"" + PAGE + "\", \"assets\": "
        + ReleaseFilesTest.releaseAssets() + "}";
    UpdateAvailable result = assertInstanceOf(UpdateAvailable.class, UpdateChecker.evaluate("1.5.0", json, LINUX));
    assertEquals("Fallout2d20CharacterBuilder-1.6.0-linux.zip", result.download().preselected().name());
    UpdateAvailable withoutAssets = assertInstanceOf(UpdateAvailable.class,
        UpdateChecker.evaluate("1.5.0", release("v1.6.0"), LINUX));
    assertNull(withoutAssets.download().preselected());
  }
}
