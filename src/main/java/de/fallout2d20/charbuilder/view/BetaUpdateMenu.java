package de.fallout2d20.charbuilder.view;

import de.fallout2d20.charbuilder.AppInfo;
import de.fallout2d20.charbuilder.update.AppVersion;
import de.fallout2d20.charbuilder.update.CheckFailed;
import de.fallout2d20.charbuilder.update.Installation;
import de.fallout2d20.charbuilder.update.ReleaseChoice;
import de.fallout2d20.charbuilder.update.ReleaseFile;
import de.fallout2d20.charbuilder.update.UnknownVersion;
import de.fallout2d20.charbuilder.update.UpToDate;
import de.fallout2d20.charbuilder.update.UpdateAvailable;
import de.fallout2d20.charbuilder.update.UpdateCheckResult;
import de.fallout2d20.charbuilder.update.UpdateChecker;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Beta → Update check: every path of Help → Check for Updates without a new release. The checks as version
 * {@value #OLD_VERSION} ask GitHub for real and download the files of the latest release for real; the other
 * results are made up and need no network.
 */
final class BetaUpdateMenu {

  /** Older than every release, so the latest release always counts as an update. */
  static final @NonNull String OLD_VERSION = "0.0.1";

  /** A valid checksum no file has, so the download must fail its check. */
  static final @NonNull String WRONG_SHA256 = "0".repeat(64);

  private BetaUpdateMenu() {}

  /** @param show shows the result of a check like Help → Check for Updates */
  static @NonNull Menu create(@NonNull Consumer<CompletableFuture<UpdateCheckResult>> show) {
    Installation running = Installation.current();
    Installation installed = new Installation(running.os(), running.arch(), true);
    Installation portable = new Installation(running.os(), running.arch(), false);
    return new Menu("Update check", null,
        item("Check as portable " + OLD_VERSION, show, () -> UpdateChecker.check(OLD_VERSION, portable)),
        item("Check as installed " + OLD_VERSION, show, () -> UpdateChecker.check(OLD_VERSION, installed)),
        item("Download with wrong checksum", show,
            () -> UpdateChecker.check(OLD_VERSION, running).thenApply(BetaUpdateMenu::wrongChecksums)),
        new SeparatorMenuItem(),
        item("Show: up to date", show, () -> done(new UpToDate(runningVersion()))),
        item("Show: unknown version", show,
            () -> done(new UnknownVersion("dev-build", "v9.9.9", AppInfo.LATEST_RELEASE_PAGE))),
        item("Show: check failed", show,
            () -> done(new CheckFailed("Beta: a made-up failure, no request was sent."))));
  }

  private static @NonNull MenuItem item(@NonNull String label,
      @NonNull Consumer<CompletableFuture<UpdateCheckResult>> show,
      @NonNull Supplier<CompletableFuture<UpdateCheckResult>> check) {
    MenuItem item = new MenuItem(label);
    item.setOnAction(_ -> show.accept(check.get()));
    return item;
  }

  private static @NonNull CompletableFuture<UpdateCheckResult> done(@NonNull UpdateCheckResult result) {
    return CompletableFuture.completedFuture(result);
  }

  private static @NonNull AppVersion runningVersion() {
    AppVersion version = AppVersion.parse(AppInfo.version());
    return version != null ? version : new AppVersion(0, 0, 0);
  }

  /** An offered update with {@link #WRONG_SHA256} for its files; any other result unchanged. */
  static @NonNull UpdateCheckResult wrongChecksums(@NonNull UpdateCheckResult result) {
    if (!(result instanceof UpdateAvailable available)) {
      return result;
    }
    ReleaseChoice choice = available.download();
    return new UpdateAvailable(available.current(), available.latest(), available.pageUrl(),
        new ReleaseChoice(wrongChecksum(choice.installer()), wrongChecksum(choice.portable()), choice.installed()));
  }

  private static @Nullable ReleaseFile wrongChecksum(@Nullable ReleaseFile file) {
    return file == null ? null : new ReleaseFile(file.name(), file.url(), file.size(), WRONG_SHA256);
  }
}
