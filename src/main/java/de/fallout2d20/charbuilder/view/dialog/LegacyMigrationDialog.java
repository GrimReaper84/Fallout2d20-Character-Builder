package de.fallout2d20.charbuilder.view.dialog;

import de.fallout2d20.charbuilder.catalog.origin.OriginData;
import de.fallout2d20.charbuilder.model.character.Attribute;
import de.fallout2d20.charbuilder.model.character.PlayerCharacter;
import de.fallout2d20.charbuilder.model.character.Skill;
import de.fallout2d20.charbuilder.persistence.AttributeQuestion;
import de.fallout2d20.charbuilder.persistence.LegacyMigration;
import de.fallout2d20.charbuilder.persistence.MigrationChoices;
import de.fallout2d20.charbuilder.persistence.MigrationQuestions;
import de.fallout2d20.charbuilder.persistence.MigrationResult;
import de.fallout2d20.charbuilder.persistence.SaveFormatException;
import de.fallout2d20.charbuilder.persistence.TagQuestion;
import de.fallout2d20.charbuilder.persistence.TagSource;
import de.fallout2d20.charbuilder.persistence.ValueComparison;
import de.fallout2d20.charbuilder.view.Layouts;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.tbee.javafx.scene.layout.MigPane;

/**
 * Character ▸ Convert Legacy Character… (issue #4): three pages that turn an imported character into a native one
 * with the same values ({@link LegacyMigration}). Page 1 asks what the old app did not store, page 2 compares every
 * value, page 3 lists what goes away. Nothing changes before Convert; Back and Next keep the choices.
 */
public final class LegacyMigrationDialog {

  /**
   * Fixed for all pages: the window does not grow when Next shows the larger comparison. The height is the smallest
   * one; page 1 raises it to what its questions need ({@link #fitToFirstPage()}).
   */
  private static final double WIDTH = 780;
  private static final double HEIGHT = 350;
  private static final @NonNull String HINT_STYLE = "-fx-text-fill: #a35200;";
  private static final @NonNull String DIFFERS_STYLE = "-fx-text-fill: #b00020; -fx-font-weight: bold;";
  private static final @NonNull String HEADING_STYLE = "-fx-font-weight: bold;";
  private static final int PAGES = 3;

  private final @NonNull PlayerCharacter character;
  private final @NonNull Consumer<String> open;
  private final @NonNull MigrationQuestions questions;
  private final @NonNull Dialog<ButtonType> dialog = new Dialog<>();
  /** Per Tag skill the radio buttons of its possible sources; kept across pages, so Back shows the choice. */
  private final @NonNull Map<Skill, ToggleGroup> tagGroups = new EnumMap<>(Skill.class);
  private final @NonNull Map<String, List<ComboBox<Attribute>>> traitBoxes = new LinkedHashMap<>();
  private final @NonNull Map<String, List<ComboBox<Attribute>>> perkBoxes = new LinkedHashMap<>();
  private final @NonNull Label missing = new Label();
  private final @NonNull ButtonType back = new ButtonType("Back", ButtonBar.ButtonData.BACK_PREVIOUS);
  private final @NonNull ButtonType next = new ButtonType("Next", ButtonBar.ButtonData.NEXT_FORWARD);
  private final @NonNull ButtonType convert = new ButtonType("Convert", ButtonBar.ButtonData.OK_DONE);
  private int page;
  private @Nullable MigrationResult result;

  private LegacyMigrationDialog(@Nullable Window owner, @NonNull PlayerCharacter character,
      @NonNull Consumer<String> open) {
    this.character = character;
    this.open = open;
    this.questions = LegacyMigration.questions(character);
    dialog.initOwner(owner);
    dialog.setTitle("Convert Legacy Character");
    dialog.setResizable(true);
    dialog.getDialogPane().setPrefSize(WIDTH, HEIGHT);
    dialog.getDialogPane().getButtonTypes().setAll(back, next, convert, ButtonType.CANCEL);
    dialog.getDialogPane().lookupButton(back).addEventFilter(ActionEvent.ACTION, event -> {
      event.consume();
      show(page - 1);
    });
    dialog.getDialogPane().lookupButton(next).addEventFilter(ActionEvent.ACTION, event -> {
      event.consume();
      show(page + 1);
    });
    missing.setStyle(HINT_STYLE);
    wrap(missing);
  }

  /**
   * Shows the wizard and waits until it is closed.
   *
   * @param open opens a web page (for the error dialog)
   * @return the converted character after Convert; empty after Cancel or an error (then the error was shown)
   */
  public static @NonNull Optional<PlayerCharacter> show(@Nullable Window owner, @NonNull PlayerCharacter character,
      @NonNull Consumer<String> open) {
    LegacyMigrationDialog wizard = new LegacyMigrationDialog(owner, character, open);
    wizard.show(0);
    wizard.fitToFirstPage();
    Optional<ButtonType> answer = wizard.dialog.showAndWait();
    MigrationResult converted = wizard.result;
    if (answer.isEmpty() || !wizard.convert.equals(answer.get()) || converted == null) {
      return Optional.empty();
    }
    return Optional.of(converted.converted());
  }

  /**
   * Makes page 1 fit: before the dialog opens, it is laid out once at its real width, so the wrapped texts
   * (explanation, hints) get their real line count; what page 1 then needs becomes the dialog's start height (at least
   * {@link #HEIGHT}) and the minimum of the dialog and of its window. Called once, while page 1 is shown.
   */
  private void fitToFirstPage() {
    DialogPane pane = dialog.getDialogPane();
    if (!(pane.getContent() instanceof Region content)) {
      return;
    }
    pane.applyCss();
    pane.resize(WIDTH, HEIGHT);
    pane.layout();
    double needed = pane.getHeight() - content.getHeight() + content.prefHeight(content.getWidth());
    pane.setMinHeight(needed);
    pane.setPrefHeight(Math.max(HEIGHT, needed));
    dialog.setOnShown(_ -> {
      if (pane.getScene().getWindow() instanceof Stage stage) {
        // The window's minimum is the pane's plus its decorations (title bar, borders).
        stage.setMinHeight(needed + stage.getHeight() - pane.getScene().getHeight());
      }
    });
  }

  /**
   * Wraps a text and keeps all its lines: a layout short of room would otherwise squeeze it to one line ending in
   * "…" instead of clipping the page.
   */
  private static void wrap(@NonNull Label label) {
    label.setWrapText(true);
    label.setMinHeight(Region.USE_PREF_SIZE);
  }

  /** Shows a page; going to page 2 or 3 recalculates the candidate from the current choices. */
  private void show(int newPage) {
    if (newPage > 0) {
      try {
        result = LegacyMigration.candidate(character, choices());
      } catch (SaveFormatException e) {
        // A bug, not a user error: show it like every unexpected error, and stay on the page.
        ErrorDialog.show(dialog.getOwner(), "The character could not be converted.", e, open);
        return;
      }
    }
    page = Math.clamp(newPage, 0, PAGES - 1);
    dialog.setHeaderText("Step " + (page + 1) + " of " + PAGES + ": " + switch (page) {
      case 0 -> "What the old app did not store";
      case 1 -> "Values before and after";
      default -> "Convert";
    });
    dialog.getDialogPane().setContent(switch (page) {
      case 0 -> choicesPage();
      case 1 -> comparisonPage();
      default -> summaryPage();
    });
    visible(back, page > 0);
    visible(next, page < PAGES - 1);
    visible(convert, page == PAGES - 1);
    updateMissing();
  }

  private void visible(@NonNull ButtonType type, boolean shown) {
    Node button = dialog.getDialogPane().lookupButton(type);
    button.setVisible(shown);
    button.setManaged(shown);
  }

  // ---- Page 1: choices ----

  private @NonNull Node choicesPage() {
    VBox page1 = new VBox(Layouts.GAP);
    Label intro = new Label("The old app saved only the final values. To keep them exactly, tell where each Tag"
        + " skill comes from and which attributes the traits and perks below raised.");
    wrap(intro);
    page1.getChildren().add(intro);
    if (questions.isEmpty()) {
      page1.getChildren().add(new Label("Nothing to choose for this character."));
      return page1;
    }
    if (!questions.tags().isEmpty()) {
      page1.getChildren().addAll(tagSourcesExplained(), tagTable());
    }
    MigPane form = Layouts.dialogForm();
    attributeRows(form, questions.traits(), traitBoxes);
    attributeRows(form, questions.perks(), perkBoxes);
    page1.getChildren().addAll(form, missing);
    return page1;
  }

  /** What the Tag sources in the table's columns mean; only the sources that occur for this character. */
  private @NonNull Node tagSourcesExplained() {
    Set<TagSource> sources = EnumSet.noneOf(TagSource.class);
    questions.tags().forEach(question -> sources.addAll(question.options()));
    List<String> lines = new ArrayList<>();
    lines.add("• Free Tag: one of the three Tag skills every character picks at creation (CRB p. 58); the Educated"
        + " trait adds one (CRB p. 56).");
    if (sources.contains(TagSource.ORIGIN_EXTRA)) {
      String origin = character.getOriginData().map(OriginData::name).orElse("The origin");
      lines.add("• Origin: " + origin + " grants one more Tag skill on top of these, from the skills it allows.");
    }
    if (sources.contains(TagSource.PERK)) {
      lines.add("• Tag! perk: a skill tagged later with the Tag! perk (CRB p. 73).");
    }
    lines.add("A Tag skill works the same whatever its source. The source only decides what it counts against, so"
        + " the converted character adds up like a new one.");
    Label explained = new Label(String.join("\n", lines));
    wrap(explained);
    return explained;
  }

  /**
   * One row per Tag skill with a radio button per possible source; the columns are the sources that occur for this
   * character (usually Free Tag and Origin). A source a skill cannot have leaves its cell empty.
   */
  private @NonNull Node tagTable() {
    Set<TagSource> columns = EnumSet.noneOf(TagSource.class);
    questions.tags().forEach(question -> columns.addAll(question.options()));
    MigPane table = Layouts.table(1 + columns.size());
    heading(table, "Tag skill");
    for (TagSource source : columns) {
      heading(table, source.toString());
    }
    for (TagQuestion question : questions.tags()) {
      ToggleGroup group = tagGroups.computeIfAbsent(question.skill(), _ -> sourceGroup(question));
      table.add(new Label(question.skill().displayName()));
      for (TagSource source : columns) {
        Toggle radio = group.getToggles().stream().filter(toggle -> toggle.getUserData() == source).findFirst()
            .orElse(null);
        table.add(radio instanceof RadioButton button ? button : new Label());
      }
    }
    return table;
  }

  /** The radio buttons of a Tag skill's sources, Free Tag selected. */
  private @NonNull ToggleGroup sourceGroup(@NonNull TagQuestion question) {
    ToggleGroup group = new ToggleGroup();
    for (TagSource source : question.options()) {
      RadioButton button = new RadioButton();
      button.setUserData(source);
      button.setAccessibleText(question.skill().displayName() + ": " + source);
      button.setToggleGroup(group);
      button.setSelected(source == TagSource.FREE);
    }
    group.selectedToggleProperty().addListener((_, _, _) -> updateMissing());
    return group;
  }

  private void attributeRows(@NonNull MigPane form, @NonNull List<AttributeQuestion> attributeQuestions,
      @NonNull Map<String, List<ComboBox<Attribute>>> boxes) {
    for (AttributeQuestion question : attributeQuestions) {
      List<ComboBox<Attribute>> row = boxes.computeIfAbsent(question.id(), _ -> {
        List<ComboBox<Attribute>> created = new ArrayList<>();
        for (int i = 0; i < question.count(); i++) {
          ComboBox<Attribute> box = new ComboBox<>();
          box.getItems().setAll(Attribute.values());
          box.setPromptText("Attribute");
          if (i < question.known().size()) {
            box.setValue(question.known().get(i));
          }
          box.valueProperty().addListener((_, _, _) -> updateMissing());
          created.add(box);
        }
        return created;
      });
      HBox boxesRow = new HBox(Layouts.GAP);
      boxesRow.getChildren().addAll(row);
      form.add(new Label(question.name()));
      form.add(boxesRow);
    }
  }

  private @NonNull MigrationChoices choices() {
    Map<Skill, TagSource> tags = new EnumMap<>(Skill.class);
    tagGroups.forEach((skill, group) -> {
      if (group.getSelectedToggle() instanceof Toggle selected && selected.getUserData() instanceof TagSource source) {
        tags.put(skill, source);
      }
    });
    return new MigrationChoices(tags, attributes(traitBoxes), attributes(perkBoxes));
  }

  /** The chosen attributes per id; an id with an empty box is left out (it counts as missing). */
  private static @NonNull Map<String, List<Attribute>> attributes(
      @NonNull Map<String, List<ComboBox<Attribute>>> boxes) {
    Map<String, List<Attribute>> chosen = new LinkedHashMap<>();
    boxes.forEach((id, row) -> {
      List<Attribute> values = new ArrayList<>();
      for (ComboBox<Attribute> box : row) {
        Attribute value = box.getValue();
        if (value != null) {
          values.add(value);
        }
      }
      if (values.size() == row.size()) {
        chosen.put(id, values);
      }
    });
    return chosen;
  }

  /** Next only when every choice is made (user decision: the choices are mandatory). */
  private void updateMissing() {
    List<String> open = LegacyMigration.missing(questions, choices());
    missing.setText("Next stays locked until this is done:\n"
        + String.join("\n", open.stream().map(line -> "• " + line).toList()));
    missing.setVisible(!open.isEmpty());
    dialog.getDialogPane().lookupButton(next).setDisable(page == 0 && !open.isEmpty());
  }

  // ---- Page 2: comparison ----

  private @NonNull Node comparisonPage() {
    MigrationResult current = result;
    VBox page2 = new VBox(Layouts.GAP);
    if (current == null) {
      return page2;
    }
    Label intro = new Label((current.valuesKept()
        ? "Every value stays exactly as imported."
        : "Some values change; they are marked in red.")
        + " \"Imported\" is the value in the old file, \"Converted\" the value after Convert, and \"Built from\""
        + " shows how the regular character adds it up.");
    wrap(intro);
    MigPane table = Layouts.table(4);
    heading(table, "", "Imported", "Converted", "Built from");
    rows(table, current.attributes());
    heading(table, "Skills", "", "", "");
    rows(table, current.skills());
    heading(table, "Derived", "", "", "");
    rows(table, current.derived());
    ScrollPane scroll = new ScrollPane(table);
    scroll.setFitToWidth(true);
    VBox.setVgrow(scroll, Priority.ALWAYS);
    page2.getChildren().addAll(intro, scroll);
    section(page2, "GM corrections", "The old app allowed ranks that the regular parts (Tag, creation, level-ups)"
        + " cannot reach. To keep them, the difference becomes a GM correction, the same as − and + on the Skills"
        + " tab in GM mode, where it can be changed later.", current.corrections());
    section(page2, "Rules the character does not meet", "The values stay anyway. After Convert the builder points"
        + " these out like for any other character, but blocks nothing: fix them with your GM, or leave them.",
        current.hints());
    return page2;
  }

  /** A heading, what the lines mean, and the lines; nothing if there are no lines. */
  private static void section(@NonNull VBox page, @NonNull String title, @NonNull String meaning,
      @NonNull List<String> lines) {
    if (lines.isEmpty()) {
      return;
    }
    Label heading = new Label(title);
    heading.setStyle(HEADING_STYLE);
    Label explanation = new Label(meaning);
    wrap(explanation);
    Label content = new Label(String.join("\n", lines.stream().map(line -> "• " + line).toList()));
    content.setStyle(HINT_STYLE);
    wrap(content);
    page.getChildren().addAll(heading, explanation, content);
  }

  private static void heading(@NonNull MigPane table, @NonNull String... texts) {
    for (String text : texts) {
      Label label = new Label(text);
      label.setStyle(HEADING_STYLE);
      table.add(label);
    }
  }

  private static void rows(@NonNull MigPane table, @NonNull List<ValueComparison> rows) {
    for (ValueComparison row : rows) {
      Label converted = new Label(Integer.toString(row.converted()));
      if (row.differs()) {
        converted.setStyle(DIFFERS_STYLE);
      }
      table.add(new Label(row.name()));
      table.add(new Label(Integer.toString(row.imported())));
      table.add(converted);
      table.add(new Label(row.builtFrom()));
    }
  }

  // ---- Page 3: summary ----

  private @NonNull Node summaryPage() {
    MigrationResult current = result;
    VBox page3 = new VBox(Layouts.GAP);
    if (current == null) {
      return page3;
    }
    Label what = new Label("After Convert the character is a regular one: the \"(legacy)\" and \"(imported)\""
        + " marks disappear, the Tag sources and attribute choices count like in a new character, and every rule"
        + " applies as usual. The change is saved with the next Save; closing without saving keeps the file as it is.");
    wrap(what);
    page3.getChildren().add(what);
    if (current.removed().isEmpty()) {
      page3.getChildren().add(new Label("The import left no other legacy data behind."));
    } else {
      Label removed = new Label("This legacy data, which no part of the app uses, will be removed:\n"
          + String.join("\n", current.removed().stream().map(line -> "• " + line).toList()));
      wrap(removed);
      removed.setStyle(HINT_STYLE);
      page3.getChildren().add(removed);
    }
    return page3;
  }
}
