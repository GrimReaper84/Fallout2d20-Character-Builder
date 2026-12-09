package de.fallout2d20.charbuilder.update;

import java.util.Locale;
import org.jspecify.annotations.NonNull;

/** The operating systems the release builds exist for, plus everything else. */
public enum OperatingSystem {
  WINDOWS,
  LINUX,
  MAC,
  OTHER;

  /** The system named by the {@code os.name} system property. */
  public static @NonNull OperatingSystem of(@NonNull String osName) {
    String name = osName.toLowerCase(Locale.ROOT);
    if (name.startsWith("windows")) {
      return WINDOWS;
    }
    if (name.startsWith("mac") || name.startsWith("darwin")) {
      return MAC;
    }
    return name.startsWith("linux") ? LINUX : OTHER;
  }
}
