package de.fallout2d20.charbuilder.update;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Where a release file goes in the download folder, without overwriting anything. */
public final class DownloadTarget {

  private DownloadTarget() {}

  /**
   * The file of that name in the folder if it is already there with the expected checksum.
   *
   * @return {@code null} if there is no such file or it differs
   */
  static @Nullable Path existing(@NonNull Path folder, @NonNull ReleaseFile file) {
    Path path = folder.resolve(file.name());
    try {
      return Files.isRegularFile(path) && sha256(path).equals(file.sha256()) ? path : null;
    } catch (IOException _) {
      return null;
    }
  }

  /** The file name in the folder, or with " (1)", " (2)" … before the extension if the name is taken. */
  static @NonNull Path free(@NonNull Path folder, @NonNull String name) {
    Path path = folder.resolve(name);
    int dot = name.lastIndexOf('.');
    String base = dot > 0 ? name.substring(0, dot) : name;
    String extension = dot > 0 ? name.substring(dot) : "";
    for (int number = 1; Files.exists(path) || Files.exists(part(path)); number++) {
      path = folder.resolve(base + " (" + number + ")" + extension);
    }
    return path;
  }

  /** The file the download writes to until its checksum is confirmed. */
  static @NonNull Path part(@NonNull Path target) {
    return target.resolveSibling(target.getFileName() + ".part");
  }

  static @NonNull String sha256(@NonNull Path file) throws IOException {
    MessageDigest digest = newDigest();
    try (InputStream in = Files.newInputStream(file)) {
      byte[] buffer = new byte[64 * 1024];
      for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
        digest.update(buffer, 0, read);
      }
    }
    return HexFormat.of().formatHex(digest.digest());
  }

  static @NonNull MessageDigest newDigest() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      // Every Java runtime has to provide SHA-256.
      throw new IllegalStateException(e);
    }
  }
}
