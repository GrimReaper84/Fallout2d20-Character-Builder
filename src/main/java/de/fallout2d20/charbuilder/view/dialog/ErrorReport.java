package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.AppInfo;
import java.io.PrintWriter;
import java.io.StringWriter;
import org.jspecify.annotations.NonNull;

/**
 * The text of an error for the user: a short reason, and details to paste into an issue (app version, system, Java
 * and the stack trace). It names nothing about the user beyond what the stack trace's messages contain, such as a
 * file path; the user decides what to paste.
 */
final class ErrorReport {

  private ErrorReport() {}

  /**
   * The message of the error, or its class name if it has none; with the cause's, if there is one. A wrapper whose
   * message is only its cause's text (such as {@code new UncheckedIOException(e)}) gives the cause's reason alone.
   */
  static @NonNull String reason(@NonNull Throwable error) {
    Throwable cause = error.getCause();
    if (cause == null) {
      return describe(error);
    }
    if (cause.toString().equals(error.getMessage())) {
      return reason(cause);
    }
    return describe(error) + " (caused by " + describe(cause) + ")";
  }

  private static @NonNull String describe(@NonNull Throwable error) {
    String message = error.getMessage();
    return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
  }

  /** App version, operating system, Java version and the full stack trace. */
  static @NonNull String details(@NonNull Throwable error) {
    StringWriter trace = new StringWriter();
    try (PrintWriter writer = new PrintWriter(trace)) {
      error.printStackTrace(writer);
    }
    return AppInfo.NAME + " " + AppInfo.version() + "\n"
        + "System: " + System.getProperty("os.name", "?") + " " + System.getProperty("os.version", "?")
        + " (" + System.getProperty("os.arch", "?") + ")\n"
        + "Java: " + System.getProperty("java.version", "?") + " (" + System.getProperty("java.vendor", "?") + ")\n"
        + "\n" + trace;
  }
}
