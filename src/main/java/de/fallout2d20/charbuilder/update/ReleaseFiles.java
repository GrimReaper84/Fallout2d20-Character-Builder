package de.fallout2d20.charbuilder.update;

import com.fasterxml.jackson.databind.JsonNode;
import de.fallout2d20.charbuilder.AppInfo;
import java.util.Locale;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Picks the files of a release that fit the running platform. The release workflow builds an installer and a
 * portable zip for Windows x64 ({@code .msi}, {@code -win.zip}), Linux x64 ({@code _amd64.deb}, {@code -linux.zip})
 * and macOS on Apple silicon ({@code .dmg}, {@code -mac-aarch64.zip}); other platforms get no file. A file is only
 * offered with the SHA-256 checksum GitHub publishes for it and only from the project's own release downloads.
 */
public final class ReleaseFiles {

  private static final @NonNull String DIGEST_PREFIX = "sha256:";

  private ReleaseFiles() {}

  /**
   * The installer and the portable zip of the platform among the release's files.
   *
   * @param assets the {@code assets} array of GitHub's release answer
   */
  public static @NonNull ReleaseChoice pick(@NonNull JsonNode assets, @NonNull Installation installation) {
    String installerSuffix = installerSuffix(installation);
    String portableSuffix = portableSuffix(installation);
    ReleaseFile installer = null;
    ReleaseFile portable = null;
    for (JsonNode asset : assets) {
      ReleaseFile file = file(asset);
      if (file == null) {
        continue;
      }
      if (installerSuffix != null && file.name().endsWith(installerSuffix)) {
        installer = file;
      } else if (portableSuffix != null && file.name().endsWith(portableSuffix)) {
        portable = file;
      }
    }
    return new ReleaseChoice(installer, portable, installation.installed());
  }

  private static @Nullable String installerSuffix(@NonNull Installation installation) {
    return switch (installation.os()) {
      case WINDOWS -> installation.isX64() ? ".msi" : null;
      case LINUX -> installation.isX64() ? "_amd64.deb" : null;
      case MAC -> installation.isArm64() ? ".dmg" : null;
      case OTHER -> null;
    };
  }

  private static @Nullable String portableSuffix(@NonNull Installation installation) {
    return switch (installation.os()) {
      case WINDOWS -> installation.isX64() ? "-win.zip" : null;
      case LINUX -> installation.isX64() ? "-linux.zip" : null;
      case MAC -> installation.isArm64() ? "-mac-aarch64.zip" : null;
      case OTHER -> null;
    };
  }

  /**
   * The asset as a file; {@code null} without checksum, from a foreign address, with a name that is not the last part
   * of its address or otherwise unusable.
   */
  private static @Nullable ReleaseFile file(@NonNull JsonNode asset) {
    String name = asset.path("name").asText("");
    String url = asset.path("browser_download_url").asText("");
    String digest = asset.path("digest").asText("").toLowerCase(Locale.ROOT);
    long size = asset.path("size").asLong(-1);
    if (!url.startsWith(AppInfo.REPOSITORY + "/releases/download/") || !url.endsWith("/" + name)
        || !digest.startsWith(DIGEST_PREFIX) || size <= 0) {
      return null;
    }
    try {
      return new ReleaseFile(name, url, size, digest.substring(DIGEST_PREFIX.length()));
    } catch (IllegalArgumentException _) {
      return null;
    }
  }
}
