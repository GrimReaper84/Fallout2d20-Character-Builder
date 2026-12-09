package de.fallout2d20.charbuilder.update;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.fallout2d20.charbuilder.AppInfo;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.jspecify.annotations.NonNull;

/**
 * Asks GitHub for the project's latest release and compares it with the running version. The check runs only when
 * the user asks for it; the request carries the app name and version as its {@code User-Agent} and nothing else.
 * Drafts and pre-releases do not count, because GitHub leaves them out of the latest release.
 */
public final class UpdateChecker {

  private static final @NonNull Duration TIMEOUT = Duration.ofSeconds(10);
  private static final @NonNull ObjectMapper MAPPER = new ObjectMapper();
  private static final @NonNull HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(TIMEOUT)
      .followRedirects(HttpClient.Redirect.NORMAL).build();

  private UpdateChecker() {}

  /**
   * Starts the check in the background.
   *
   * @return completes with the result, off the JavaFX thread once a request was sent; never completes
   *     exceptionally, every error becomes a {@link CheckFailed}, also one while building the request (such as a
   *     version with characters a header can not carry)
   */
  public static @NonNull CompletableFuture<UpdateCheckResult> check(@NonNull String runningVersion) {
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create(AppInfo.LATEST_RELEASE_API)).timeout(TIMEOUT)
          .header("Accept", "application/vnd.github+json")
          .header("User-Agent", "Fallout2d20-Character-Builder/" + runningVersion)
          .GET().build();
      return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
          .thenApply(response -> evaluate(runningVersion, response.statusCode(), response.body()))
          .exceptionally(UpdateChecker::failure);
    } catch (RuntimeException e) {
      return CompletableFuture.completedFuture(failure(e));
    }
  }

  /** The result for an HTTP answer: only status 200 carries a release. */
  static @NonNull UpdateCheckResult evaluate(@NonNull String runningVersion, int status, @NonNull String body) {
    return switch (status) {
      case 200 -> evaluate(runningVersion, body);
      case 404 -> new CheckFailed("GitHub knows no release of the program (status 404).");
      case 403, 429 -> new CheckFailed("GitHub refused the request, probably too many checks in a short time (status "
          + status + "). Try again later.");
      default -> new CheckFailed("GitHub answered with status " + status + ".");
    };
  }

  /**
   * The result for the JSON of GitHub's latest release: its {@code tag_name} compared with the running version,
   * its {@code html_url} as the page to open, if it is a page of the project's repository (otherwise the latest
   * release page, so the browser only ever opens the project's own pages).
   */
  static @NonNull UpdateCheckResult evaluate(@NonNull String runningVersion, @NonNull String json) {
    JsonNode release;
    try {
      release = MAPPER.readTree(json);
    } catch (JsonProcessingException _) {
      return new CheckFailed("GitHub's answer could not be read.");
    }
    JsonNode tag = release.path("tag_name");
    if (!tag.isTextual() || tag.asText().isBlank()) {
      return new CheckFailed("GitHub's answer names no release version.");
    }
    JsonNode page = release.path("html_url");
    String pageUrl = page.isTextual() && page.asText().startsWith(AppInfo.REPOSITORY + "/") ? page.asText()
        : AppInfo.LATEST_RELEASE_PAGE;
    AppVersion current = AppVersion.parse(runningVersion);
    AppVersion latest = AppVersion.parse(tag.asText());
    if (current == null || latest == null) {
      return new UnknownVersion(runningVersion, tag.asText(), pageUrl);
    }
    return latest.compareTo(current) > 0 ? new UpdateAvailable(current, latest, pageUrl) : new UpToDate(current);
  }

  /** The result for a request that did not get an answer. */
  static @NonNull UpdateCheckResult failure(@NonNull Throwable error) {
    Throwable inner = error.getCause();
    Throwable cause = error instanceof CompletionException && inner != null ? inner : error;
    return switch (cause) {
      case HttpTimeoutException _ -> new CheckFailed("GitHub did not answer within " + TIMEOUT.toSeconds()
          + " seconds.");
      case IOException _ -> new CheckFailed("There is no connection to GitHub. Are you online?");
      default -> new CheckFailed("The check failed unexpectedly: " + cause);
    };
  }
}
