package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.update.AppVersion;
import de.fallout2d20.charbuilder.update.Download;
import de.fallout2d20.charbuilder.update.DownloadCancelled;
import de.fallout2d20.charbuilder.update.DownloadFailed;
import de.fallout2d20.charbuilder.update.DownloadResult;
import de.fallout2d20.charbuilder.update.Downloaded;
import de.fallout2d20.charbuilder.update.ReleaseFile;
import de.fallout2d20.charbuilder.view.Layouts;
import java.nio.file.Path;
import java.util.function.Consumer;
import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Downloads a release file in the background with a progress bar and Cancel, then offers its folder (or, after a
 * failure, the release page). Closing the dialog during the download cancels it.
 */
final class DownloadDialog {

  private static final double WIDTH = 460;

  private DownloadDialog() {}

  /**
   * Starts the download and shows its progress until the user closes the dialog.
   *
   * @param open opens a web page or a folder (as file URI)
   */
  static void show(@Nullable Window owner, @NonNull ReleaseFile file, @NonNull AppVersion version,
      @NonNull Path folder, @NonNull String pageUrl, @NonNull Consumer<String> open) {
    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.initOwner(owner);
    dialog.setTitle("Download");
    dialog.setHeaderText("Downloading version " + version);
    Task<DownloadResult> task = new Task<>() {
      @Override
      protected @NonNull DownloadResult call() {
        return Download.run(file, folder, written -> updateProgress(written, file.size()), this::isCancelled);
      }
    };
    ProgressBar bar = new ProgressBar();
    bar.setPrefWidth(WIDTH);
    bar.progressProperty().bind(task.progressProperty());
    Label amount = new Label();
    amount.textProperty().bind(Bindings.createStringBinding(() -> DownloadOffer.megabytes(
        Math.max(0, (long) task.getWorkDone())) + " of " + DownloadOffer.megabytes(file.size()),
        task.workDoneProperty()));
    Label message = new Label(file.name());
    message.setWrapText(true);
    message.setMaxWidth(WIDTH);
    dialog.getDialogPane().setContent(new VBox(Layouts.GAP, message, bar, amount));
    dialog.getDialogPane().getButtonTypes().setAll(ButtonType.CANCEL);

    ButtonType openFolder = new ButtonType("Open download folder", ButtonBar.ButtonData.OK_DONE);
    ButtonType openPage = new ButtonType("Open release page", ButtonBar.ButtonData.OK_DONE);
    // Hidden parts give their space back, and the window grows with the longer result text.
    bar.managedProperty().bind(bar.visibleProperty());
    amount.managedProperty().bind(amount.visibleProperty());
    Consumer<DownloadResult> finish = result -> {
      switch (result) {
        case Downloaded(Path saved, boolean reused) -> {
          dialog.setHeaderText("Download complete");
          message.setText(saved.getFileName() + (reused ? " was already in " : " is saved in ") + folder
              + ", and it matches the checksum GitHub publishes for it.");
          bar.setVisible(false);
          amount.setVisible(false);
          dialog.getDialogPane().getButtonTypes().setAll(openFolder, ButtonType.CLOSE);
        }
        case DownloadFailed(String reason) -> {
          dialog.setHeaderText("Download failed");
          message.setText(reason + " You can still download it from the release page.");
          bar.setVisible(false);
          amount.setVisible(false);
          dialog.getDialogPane().getButtonTypes().setAll(openPage, ButtonType.CLOSE);
        }
        case DownloadCancelled _ -> {
          // Only after a cancel, and the dialog is closed by then: a cancelled task reports no success.
        }
      }
      dialog.getDialogPane().getScene().getWindow().sizeToScene();
    };
    task.setOnSucceeded(_ -> finish.accept(task.getValue()));
    task.setOnFailed(_ -> finish.accept(
        new DownloadFailed("The download failed unexpectedly: " + task.getException())));
    Thread thread = new Thread(task, "update-download");
    thread.setDaemon(true);
    thread.start();

    ButtonType answer = dialog.showAndWait().orElse(ButtonType.CANCEL);
    task.cancel();
    if (openFolder.equals(answer)) {
      open.accept(folder.toUri().toString());
    } else if (openPage.equals(answer)) {
      open.accept(pageUrl);
    }
  }
}
