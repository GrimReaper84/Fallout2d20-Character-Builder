package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.update.ReleaseChoice;
import de.fallout2d20.charbuilder.update.ReleaseFile;
import de.fallout2d20.charbuilder.view.Layouts;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The download part of the update dialog: installer or portable zip (the running kind preselected) and the folder
 * to save to, which the user can change; a changed folder is remembered.
 */
final class DownloadOffer {

  private final @NonNull VBox node;
  private final @NonNull Label folderLabel = new Label();
  private final @NonNull ToggleGroup kinds = new ToggleGroup();
  private @NonNull ReleaseFile selected;
  private @NonNull Path folder;

  DownloadOffer(@NonNull ReleaseChoice choice, @NonNull ReleaseFile preselected, @NonNull Path folder,
      @NonNull Consumer<Path> rememberFolder) {
    this.selected = preselected;
    this.folder = folder;
    VBox options = new VBox(Layouts.ROW_GAP);
    addOption(options, "Installer", choice.installer());
    addOption(options, "Portable zip", choice.portable());
    folderLabel.setText(folder.toString());
    Button change = new Button("Change…");
    change.setOnAction(_ -> chooseFolder(change, rememberFolder));
    HBox folderRow = new HBox(Layouts.GAP, new Label("Save to:"), folderLabel, change);
    folderRow.setAlignment(Pos.CENTER_LEFT);
    node = new VBox(Layouts.GAP, options, folderRow);
  }

  @NonNull Node node() {
    return node;
  }

  @NonNull ReleaseFile selected() {
    return selected;
  }

  @NonNull Path folder() {
    return folder;
  }

  /** A size for the user, such as "47.3 MB". */
  static @NonNull String megabytes(long bytes) {
    return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
  }

  private void addOption(@NonNull VBox options, @NonNull String kind, @Nullable ReleaseFile file) {
    if (file == null) {
      return;
    }
    RadioButton option = new RadioButton(kind + " (" + file.name() + ", " + megabytes(file.size()) + ")");
    option.setToggleGroup(kinds);
    option.setSelected(file.equals(selected));
    option.setOnAction(_ -> selected = file);
    options.getChildren().add(option);
  }

  private void chooseFolder(@NonNull Button change, @NonNull Consumer<Path> rememberFolder) {
    DirectoryChooser chooser = new DirectoryChooser();
    chooser.setTitle("Save the download to");
    if (Files.isDirectory(folder)) {
      chooser.setInitialDirectory(folder.toFile());
    }
    File chosen = chooser.showDialog(change.getScene() == null ? null : change.getScene().getWindow());
    if (chosen == null) {
      return;
    }
    folder = chosen.toPath();
    folderLabel.setText(folder.toString());
    rememberFolder.accept(folder);
  }
}
