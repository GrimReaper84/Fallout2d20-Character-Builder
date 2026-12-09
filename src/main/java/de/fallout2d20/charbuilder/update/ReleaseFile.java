package de.fallout2d20.charbuilder.update;

import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;

/**
 * One downloadable file of a release.
 *
 * @param name the file name, also used for the saved file, so only a plain name is accepted
 * @param size the size in bytes GitHub names for the file
 * @param sha256 the SHA-256 checksum GitHub publishes for the file, 64 hex digits in lower case
 */
public record ReleaseFile(@NonNull String name, @NonNull String url, long size, @NonNull String sha256) {

  private static final @NonNull Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
  /**
   * Letters, digits and a few signs, starting with a letter or digit: no folders, no drive ({@code C:x}), no NTFS
   * stream ({@code x:y}), no {@code ..}.
   */
  private static final @NonNull Pattern PLAIN_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._+()-]*");

  public ReleaseFile {
    if (!PLAIN_NAME.matcher(name).matches()) {
      throw new IllegalArgumentException("Not a plain file name: " + name);
    }
    if (!SHA256.matcher(sha256).matches()) {
      throw new IllegalArgumentException("Not a SHA-256 checksum: " + sha256);
    }
  }
}
