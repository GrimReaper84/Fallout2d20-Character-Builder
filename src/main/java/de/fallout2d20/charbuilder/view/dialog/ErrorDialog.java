package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.AppInfo;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.stage.Window;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * An unexpected error: header, short reason and expandable details to copy into an issue, with a button to the
 * issue list. Packaged programs have no visible console, so without it such an error would go unnoticed (issue #3).
 */
public final class ErrorDialog {

  private static final double DETAILS_WIDTH = 640;
  private static final double DETAILS_HEIGHT = 260;

  private static final @NonNull ButtonType ISSUES = new ButtonType("Open issues page", ButtonBar.ButtonData.OTHER);

  /** Whether the safety net shows a dialog right now; further errors meanwhile only go to the console. */
  private static boolean showingUncaught;

  private ErrorDialog() {}

  /**
   * Shows the error and waits until the dialog is closed.
   *
   * @param open opens a web page (the issue list)
   */
  public static void show(@Nullable Window owner, @NonNull String header, @NonNull Throwable error,
      @NonNull Consumer<String> open) {
    create(owner, header, error).showAndWait().filter(ISSUES::equals)
        .ifPresent(_ -> open.accept(AppInfo.ISSUES_PAGE));
  }

  /**
   * Installs the safety net for errors nothing caught, on every thread: they still go to the console, and the
   * window shows them too, except an {@link OutOfMemoryError} (a dialog would need memory, too). The dialog does not
   * wait, so it may come from any point of the event processing; at most one is shown at a time, so a repeating error
   * can not flood the screen.
   *
   * @param open opens a web page (the issue list)
   */
  public static void installUncaughtHandler(@Nullable Window owner, @NonNull Consumer<String> open) {
    Thread.UncaughtExceptionHandler fallback = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
      if (fallback != null) {
        fallback.uncaughtException(thread, error);
      } else {
        System.err.println("Exception in thread \"" + thread.getName() + "\"");
        error.printStackTrace();
      }
      if (!(error instanceof OutOfMemoryError)) {
        Platform.runLater(() -> showUncaught(owner, error, open));
      }
    });
  }

  private static void showUncaught(@Nullable Window owner, @NonNull Throwable error, @NonNull Consumer<String> open) {
    if (showingUncaught) {
      return;
    }
    showingUncaught = true;
    try {
      Alert alert = create(owner, "Something went wrong", error);
      alert.setOnHidden(_ -> {
        showingUncaught = false;
        if (ISSUES.equals(alert.getResult())) {
          open.accept(AppInfo.ISSUES_PAGE);
        }
      });
      alert.show();
    } catch (RuntimeException e) {
      // Without the reset every later error would stay silent; the failure itself reaches the handler again.
      showingUncaught = false;
      throw e;
    }
  }

  private static @NonNull Alert create(@Nullable Window owner, @NonNull String header, @NonNull Throwable error) {
    Alert alert = new Alert(Alert.AlertType.ERROR);
    alert.initOwner(owner);
    alert.setTitle("Error");
    alert.setHeaderText(header);
    alert.setContentText(ErrorReport.reason(error)
        + "\n\nIf this keeps happening, please copy the details into an issue on GitHub.");
    TextArea details = new TextArea(ErrorReport.details(error));
    details.setEditable(false);
    details.setWrapText(false);
    details.setPrefSize(DETAILS_WIDTH, DETAILS_HEIGHT);
    alert.getDialogPane().setExpandableContent(details);
    alert.getButtonTypes().setAll(ISSUES, ButtonType.CLOSE);
    return alert;
  }
}
