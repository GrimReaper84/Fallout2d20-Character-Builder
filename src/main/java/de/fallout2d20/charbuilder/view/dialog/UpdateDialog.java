package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.AppInfo;
import de.fallout2d20.charbuilder.update.AppVersion;
import de.fallout2d20.charbuilder.update.CheckFailed;
import de.fallout2d20.charbuilder.update.UnknownVersion;
import de.fallout2d20.charbuilder.update.UpToDate;
import de.fallout2d20.charbuilder.update.UpdateAvailable;
import de.fallout2d20.charbuilder.update.UpdateCheckResult;
import java.util.function.Consumer;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Help → Check for Updates: the result of the check; offers the release page when there is something to download
 * or the check failed.
 */
public final class UpdateDialog {

  private UpdateDialog() {}

  /**
   * Shows the result and waits until the dialog is closed.
   *
   * @param openPage opens a web page in the browser
   */
  public static void show(@Nullable Window owner, @NonNull UpdateCheckResult result,
      @NonNull Consumer<String> openPage) {
    Alert alert = new Alert(result instanceof CheckFailed ? Alert.AlertType.WARNING : Alert.AlertType.INFORMATION);
    alert.initOwner(owner);
    alert.setTitle("Check for Updates");
    String page = switch (result) {
      case UpToDate(AppVersion current) -> {
        alert.setHeaderText("You are up to date");
        alert.setContentText("You are running version " + current + "; there is no newer release.");
        yield null;
      }
      case UpdateAvailable(AppVersion current, AppVersion latest, String url) -> {
        alert.setHeaderText("Version " + latest + " is available");
        alert.setContentText("You are running version " + current
            + ". The release page lists the changes and the downloads for every system.");
        yield url;
      }
      case UnknownVersion(String running, String latestTag, String url) -> {
        alert.setHeaderText("Latest release: " + latestTag);
        alert.setContentText("The running version \"" + running + "\" can not be compared with it.");
        yield url;
      }
      case CheckFailed(String reason) -> {
        alert.setHeaderText("Could not check for updates");
        alert.setContentText(reason + " You can still open the page of the latest release.");
        yield AppInfo.LATEST_RELEASE_PAGE;
      }
    };
    if (page == null) {
      alert.showAndWait();
      return;
    }
    ButtonType open = new ButtonType("Open release page", ButtonBar.ButtonData.OK_DONE);
    alert.getButtonTypes().setAll(open, ButtonType.CLOSE);
    if (open.equals(alert.showAndWait().orElse(null))) {
      openPage.accept(page);
    }
  }
}
