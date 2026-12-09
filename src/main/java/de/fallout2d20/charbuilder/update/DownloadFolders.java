package de.fallout2d20.charbuilder.update;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The download folder the operating system has set up, also when the user moved it: on Windows the "Downloads"
 * known folder of the shell, on Linux {@code XDG_DOWNLOAD_DIR} of the user directories, on macOS
 * {@code ~/Downloads}. Falls back to {@code ~/Downloads} and then the home folder. Asking Windows starts a process,
 * so call it off the JavaFX thread.
 */
public final class DownloadFolders {

  /**
   * Asks the Windows shell for the "Downloads" known folder, which follows a folder the user moved, already resolved
   * (no {@code %VARIABLES%}), and prints it as UTF-8 regardless of the console's code page.
   */
  static final @NonNull List<String> WINDOWS_COMMAND = List.of("powershell.exe", "-NoProfile", "-NonInteractive",
      "-Command", "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
          + "(New-Object -ComObject Shell.Application).NameSpace('shell:Downloads').Self.Path");
  private static final long WINDOWS_TIMEOUT_SECONDS = 10;

  private static final @NonNull Pattern XDG_DOWNLOAD =
      Pattern.compile("^\\s*XDG_DOWNLOAD_DIR\\s*=\\s*\"?([^\"]*)\"?\\s*$", Pattern.MULTILINE);

  private DownloadFolders() {}

  /**
   * The folder the user chose for downloads, if it still exists, otherwise the system's download folder.
   *
   * @param saved the remembered folder; blank if none was chosen
   */
  public static @NonNull Path preferred(@NonNull String saved, @NonNull OperatingSystem os) {
    if (!saved.isBlank()) {
      try {
        Path path = Path.of(saved);
        if (Files.isDirectory(path)) {
          return path;
        }
      } catch (InvalidPathException _) {
        // A remembered folder from another system: use the system's folder.
      }
    }
    return system(os);
  }

  /** The download folder of the running system; always an existing folder. */
  public static @NonNull Path system(@NonNull OperatingSystem os) {
    Path home = Path.of(System.getProperty("user.home", "."));
    Path found = switch (os) {
      case WINDOWS -> parseShellOutput(windowsOutput());
      case LINUX -> parseUserDirs(userDirs(home), home);
      case MAC, OTHER -> null;
    };
    if (found != null && Files.isDirectory(found)) {
      return found;
    }
    Path downloads = home.resolve("Downloads");
    return Files.isDirectory(downloads) ? downloads : home;
  }

  /**
   * The folder the Windows shell printed ({@link #WINDOWS_COMMAND}), without the byte order mark and line break.
   *
   * @return {@code null} for empty or unusable output
   */
  static @Nullable Path parseShellOutput(@NonNull String output) {
    String path = output.replace("\uFEFF", "").strip();
    if (path.isEmpty() || path.contains("\n")) {
      return null;
    }
    try {
      return Path.of(path);
    } catch (InvalidPathException _) {
      return null;
    }
  }

  /**
   * The folder {@code XDG_DOWNLOAD_DIR} names in the text of {@code user-dirs.dirs}; it is either absolute or starts
   * with {@code $HOME}.
   *
   * @return {@code null} without such an entry or with another form
   */
  static @Nullable Path parseUserDirs(@NonNull String text, @NonNull Path home) {
    Matcher entry = XDG_DOWNLOAD.matcher(text);
    if (!entry.find()) {
      return null;
    }
    String value = entry.group(1);
    if (value.equals("$HOME")) {
      return home;
    }
    if (value.startsWith("$HOME/")) {
      return home.resolve(value.substring("$HOME/".length()));
    }
    return value.startsWith("/") ? Path.of(value) : null;
  }

  /** The output of the Windows command; empty if it fails or takes longer than the time limit. */
  private static @NonNull String windowsOutput() {
    try {
      Path output = Files.createTempFile("charbuilder-downloads", ".txt");
      try {
        // Into a file, not a pipe: waiting with a time limit then never blocks on unread output.
        Process process = new ProcessBuilder(WINDOWS_COMMAND).redirectErrorStream(true)
            .redirectOutput(output.toFile()).start();
        if (!process.waitFor(WINDOWS_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
          process.destroyForcibly();
          return "";
        }
        return process.exitValue() == 0 ? Files.readString(output, StandardCharsets.UTF_8) : "";
      } finally {
        Files.deleteIfExists(output);
      }
    } catch (IOException _) {
      return "";
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return "";
    }
  }

  private static @NonNull String userDirs(@NonNull Path home) {
    String configHome = System.getenv("XDG_CONFIG_HOME");
    Path config = configHome == null || configHome.isBlank() ? home.resolve(".config") : Path.of(configHome);
    try {
      return Files.readString(config.resolve("user-dirs.dirs"));
    } catch (IOException _) {
      return "";
    }
  }
}
