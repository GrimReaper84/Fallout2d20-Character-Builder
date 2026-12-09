package de.fallout2d20.charbuilder.update;

import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * A release version {@code major.minor.patch}, as {@code gradle.properties} sets it and the release tags carry it
 * ({@code v1.5.0}). Versions compare part by part as numbers, so 1.10.0 is newer than 1.9.0.
 */
public record AppVersion(int major, int minor, int patch) implements Comparable<AppVersion> {

  private static final @NonNull Pattern FORMAT = Pattern.compile("v?(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})");
  private static final @NonNull Comparator<AppVersion> ORDER = Comparator.comparingInt(AppVersion::major)
      .thenComparingInt(AppVersion::minor).thenComparingInt(AppVersion::patch);

  /**
   * Reads a version with or without a leading {@code v}.
   *
   * @return the version; {@code null} for anything else, such as {@code dev} or a pre-release suffix
   */
  public static @Nullable AppVersion parse(@NonNull String text) {
    Matcher matcher = FORMAT.matcher(text.strip());
    if (!matcher.matches()) {
      return null;
    }
    return new AppVersion(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
        Integer.parseInt(matcher.group(3)));
  }

  @Override
  public int compareTo(@NonNull AppVersion other) {
    return ORDER.compare(this, other);
  }

  @Override
  public @NonNull String toString() {
    return major + "." + minor + "." + patch;
  }
}
