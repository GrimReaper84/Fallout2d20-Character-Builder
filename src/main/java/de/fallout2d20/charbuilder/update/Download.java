package de.fallout2d20.charbuilder.update;

import de.fallout2d20.charbuilder.AppInfo;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import org.jspecify.annotations.NonNull;

/**
 * Downloads a release file into a folder. It is written to {@code <name>.part} while its SHA-256 checksum is
 * computed, and only renamed to its name when the checksum matches the one GitHub publishes; on a mismatch, an
 * error or a cancel the part file is deleted, so no broken file is ever left. The checksum comes from the same
 * source as the file: it catches broken downloads, not a tampered release. The program never runs the file.
 */
public final class Download {

  private Download() {}

  /** Downloads the file with the app's HTTP client; blocks until done, never throws. */
  public static @NonNull DownloadResult run(@NonNull ReleaseFile file, @NonNull Path folder,
      @NonNull LongConsumer progress, @NonNull BooleanSupplier cancelled) {
    return run(UpdateChecker.client(), file, folder, progress, cancelled);
  }

  /**
   * Downloads the file with the given client (a test server's in tests).
   *
   * @param progress receives the bytes written so far
   * @param cancelled asked after every chunk; true stops the download
   */
  static @NonNull DownloadResult run(@NonNull HttpClient client, @NonNull ReleaseFile file, @NonNull Path folder,
      @NonNull LongConsumer progress, @NonNull BooleanSupplier cancelled) {
    Path existing = DownloadTarget.existing(folder, file);
    if (existing != null) {
      return new Downloaded(existing, true);
    }
    Path target = DownloadTarget.free(folder, file.name());
    Path part = DownloadTarget.part(target);
    // Which side an IOException comes from: the connection or the folder.
    boolean connected = false;
    boolean writing = false;
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create(file.url()))
          .header("User-Agent", UpdateChecker.userAgent(AppInfo.version())).GET().build();
      HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
      connected = true;
      try (InputStream in = response.body()) {
        if (response.statusCode() != 200) {
          return new DownloadFailed("GitHub answered with status " + response.statusCode() + ".");
        }
        MessageDigest digest = DownloadTarget.newDigest();
        writing = true;
        try (OutputStream out = Files.newOutputStream(part)) {
          byte[] buffer = new byte[64 * 1024];
          long written = 0;
          writing = false;
          for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
            if (cancelled.getAsBoolean()) {
              return new DownloadCancelled();
            }
            written += read;
            if (written > file.size()) {
              return new DownloadFailed("GitHub sent more data than the file has, so the download was stopped.");
            }
            digest.update(buffer, 0, read);
            writing = true;
            out.write(buffer, 0, read);
            writing = false;
            progress.accept(written);
          }
          writing = true;
        }
        writing = false;
        if (!HexFormat.of().formatHex(digest.digest()).equals(file.sha256())) {
          return new DownloadFailed("The downloaded file does not match its published checksum, so it was deleted.");
        }
      }
      writing = true;
      Files.move(part, target);
      return new Downloaded(target, false);
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return new DownloadCancelled();
    } catch (IOException | RuntimeException e) {
      // A cancel interrupts the thread, which ends a blocked read with an exception.
      if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
        return new DownloadCancelled();
      }
      if (writing) {
        return new DownloadFailed("The file could not be saved in " + folder + ": " + e.getMessage());
      }
      return new DownloadFailed(connected ? "The connection to GitHub broke off during the download. Try again."
          : UpdateChecker.reason(e));
    } finally {
      deleteQuietly(part);
    }
  }

  private static void deleteQuietly(@NonNull Path part) {
    try {
      Files.deleteIfExists(part);
    } catch (IOException _) {
      // A part file that can not be deleted is visibly unfinished by its name.
    }
  }
}
