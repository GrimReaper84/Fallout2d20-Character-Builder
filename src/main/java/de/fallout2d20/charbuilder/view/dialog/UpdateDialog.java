package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.AppInfo;
import de.fallout2d20.charbuilder.update.AppVersion;
import de.fallout2d20.charbuilder.update.CheckFailed;
import de.fallout2d20.charbuilder.update.ReleaseFile;
import de.fallout2d20.charbuilder.update.UnknownVersion;
import de.fallout2d20.charbuilder.update.UpToDate;
import de.fallout2d20.charbuilder.update.UpdateAvailable;
import de.fallout2d20.charbuilder.update.UpdateCheckResult;
import de.fallout2d20.charbuilder.view.Layouts;
import java.nio.file.Path;
import java.util.function.Consumer;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Help → Check for Updates: the result of the check. A newer version can be downloaded right here (installer or
 * portable zip, {@link DownloadOffer}) or looked up on its release page; after a failure the release page is
 * offered.
 */
public final class UpdateDialog {

  private static final double WIDTH = 600;

  private UpdateDialog() {}

  /**
   * Shows the result and waits until the dialog is closed.
   *
   * @param open opens a web page or a folder (as file URI)
   * @param downloadFolder the folder to propose for a download
   * @param rememberFolder keeps a folder the user chose for the next download
   */
  public static void show(@Nullable Window owner, @NonNull UpdateCheckResult result, @NonNull Consumer<String> open,
      @NonNull Path downloadFolder, @NonNull Consumer<Path> rememberFolder) {
    switch (result) {
      case UpToDate(AppVersion current) -> message(owner, Alert.AlertType.INFORMATION, "You are up to date",
          "You are running version " + current + "; there is no newer release.", null, open);
      case UpdateAvailable available -> showAvailable(owner, available, open, downloadFolder, rememberFolder);
      case UnknownVersion(String running, String latestTag, String url) -> message(owner,
          Alert.AlertType.INFORMATION, "Latest release: " + latestTag,
          "The running version \"" + running + "\" can not be compared with it.", url, open);
      case CheckFailed(String reason) -> message(owner, Alert.AlertType.WARNING, "Could not check for updates",
          reason + " You can still open the page of the latest release.", AppInfo.LATEST_RELEASE_PAGE, open);
    }
  }

  private static void showAvailable(@Nullable Window owner, @NonNull UpdateAvailable available,
      @NonNull Consumer<String> open, @NonNull Path downloadFolder, @NonNull Consumer<Path> rememberFolder) {
    String header = "Version " + available.latest() + " is available";
    ReleaseFile preselected = available.download().preselected();
    if (preselected == null) {
      message(owner, Alert.AlertType.INFORMATION, header, "You are running version " + available.current()
          + ". The release page lists the changes and the downloads for every system.", available.pageUrl(), open);
      return;
    }
    Alert alert = alert(owner, Alert.AlertType.INFORMATION, header);
    DownloadOffer offer = new DownloadOffer(available.download(), preselected, downloadFolder, rememberFolder);
    Label text = new Label("You are running version " + available.current()
        + ". Download the new version here, or see its changes on the release page.");
    text.setWrapText(true);
    alert.getDialogPane().setContent(new VBox(Layouts.GAP, text, offer.node()));
    alert.getDialogPane().setPrefWidth(WIDTH);
    ButtonType download = new ButtonType("Download", ButtonBar.ButtonData.OK_DONE);
    ButtonType page = new ButtonType("Open release page", ButtonBar.ButtonData.OTHER);
    alert.getButtonTypes().setAll(download, page, ButtonType.CLOSE);
    ButtonType answer = alert.showAndWait().orElse(ButtonType.CLOSE);
    if (download.equals(answer)) {
      DownloadDialog.show(owner, offer.selected(), available.latest(), offer.folder(), available.pageUrl(), open);
    } else if (page.equals(answer)) {
      open.accept(available.pageUrl());
    }
  }

  /** A plain message; with a page, also the button that opens it. */
  private static void message(@Nullable Window owner, Alert.@NonNull AlertType type, @NonNull String header,
      @NonNull String text, @Nullable String page, @NonNull Consumer<String> open) {
    Alert alert = alert(owner, type, header);
    alert.setContentText(text);
    if (page == null) {
      alert.showAndWait();
      return;
    }
    ButtonType button = new ButtonType("Open release page", ButtonBar.ButtonData.OK_DONE);
    alert.getButtonTypes().setAll(button, ButtonType.CLOSE);
    if (button.equals(alert.showAndWait().orElse(null))) {
      open.accept(page);
    }
  }

  private static @NonNull Alert alert(@Nullable Window owner, Alert.@NonNull AlertType type, @NonNull String header) {
    Alert alert = new Alert(type);
    alert.initOwner(owner);
    alert.setTitle("Check for Updates");
    alert.setHeaderText(header);
    return alert;
  }
}
