package de.fallout2d20.charbuilder;

import javafx.application.Application;
import org.jspecify.annotations.NonNull;

/**
 * Main class of the application. The app runs on the classpath (ADR-051); a main class that extends
 * {@link Application} would make the Java launcher refuse to start there ("JavaFX runtime components are
 * missing"), so this class, which does not, starts {@link App}.
 */
public final class Launcher {

  private Launcher() {}

  public static void main(String @NonNull [] args) {
    Application.launch(App.class, args);
  }
}
