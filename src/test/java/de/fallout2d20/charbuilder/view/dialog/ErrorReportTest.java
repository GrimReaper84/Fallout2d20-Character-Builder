package de.fallout2d20.charbuilder.view.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.fallout2d20.charbuilder.AppInfo;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;

class ErrorReportTest {

  @Test
  void detailsContainVersionSystemJavaAndStackTrace() {
    String details = ErrorReport.details(new ExceptionInInitializerError(new IllegalStateException("no fonts")));

    assertTrue(details.startsWith(AppInfo.NAME + " " + AppInfo.version() + "\n"));
    assertTrue(details.contains("System: " + System.getProperty("os.name")));
    assertTrue(details.contains("Java: " + System.getProperty("java.version")));
    assertTrue(details.contains("java.lang.ExceptionInInitializerError"));
    assertTrue(details.contains("Caused by: java.lang.IllegalStateException: no fonts"));
    assertTrue(details.contains("at de.fallout2d20.charbuilder.view.dialog.ErrorReportTest"));
  }

  @Test
  void reasonFallsBackToTheClassNameAndAddsTheCause() {
    assertEquals("ExceptionInInitializerError (caused by no fonts)",
        ErrorReport.reason(new ExceptionInInitializerError(new IllegalStateException("no fonts"))));
    assertEquals("NoClassDefFoundError", ErrorReport.reason(new NoClassDefFoundError()));
  }

  @Test
  void wrapperWithoutOwnMessageGivesTheCausesReason() {
    assertEquals("Disk full", ErrorReport.reason(new UncheckedIOException(new IOException("Disk full"))));
    assertEquals("Disk full", ErrorReport.reason(new RuntimeException(new IOException("Disk full"))));
  }

  @Test
  void reasonIsTheMessageWhenThereIsOne() {
    assertEquals("Disk full", ErrorReport.reason(new IOException("Disk full")));
  }
}
