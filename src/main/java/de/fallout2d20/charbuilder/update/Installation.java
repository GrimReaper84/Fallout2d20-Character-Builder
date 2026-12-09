package de.fallout2d20.charbuilder.update;

import java.util.Locale;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * How the running program was installed: operating system, processor architecture and whether it came from an
 * installer (msi, deb, dmg) or is the portable zip. The native jpackage launcher of the installed programs sets the
 * system property {@code jpackage.app-path}; the start script of the zip (a jlink image) and development runs do not.
 *
 * @param arch the {@code os.arch} value in lower case, such as {@code amd64} or {@code aarch64}
 */
public record Installation(@NonNull OperatingSystem os, @NonNull String arch, boolean installed) {

  /** The running program. */
  public static @NonNull Installation current() {
    return of(System.getProperty("os.name", ""), System.getProperty("os.arch", ""),
        System.getProperty("jpackage.app-path"));
  }

  /**
   * From the values of the system properties {@code os.name}, {@code os.arch} and {@code jpackage.app-path}.
   */
  public static @NonNull Installation of(@NonNull String osName, @NonNull String osArch, @Nullable String appPath) {
    return new Installation(OperatingSystem.of(osName), osArch.toLowerCase(Locale.ROOT),
        appPath != null && !appPath.isBlank());
  }

  /** A 64-bit x86 processor ({@code amd64} on Windows and Linux, {@code x86_64} on macOS). */
  public boolean isX64() {
    return arch.equals("amd64") || arch.equals("x86_64");
  }

  /** A 64-bit ARM processor, such as Apple silicon. */
  public boolean isArm64() {
    return arch.equals("aarch64") || arch.equals("arm64");
  }
}
