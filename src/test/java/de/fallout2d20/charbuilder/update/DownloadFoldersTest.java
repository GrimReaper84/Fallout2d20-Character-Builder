package de.fallout2d20.charbuilder.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DownloadFoldersTest {

  private static final Path HOME = Path.of("/home/vault101");

  /** What PowerShell prints for a download folder moved to another drive, with byte order mark. */
  @Test
  void readsTheWindowsShellFolder() {
    assertEquals(Path.of("D:\\Spiele\\Downloads"),
        DownloadFolders.parseShellOutput("\uFEFFD:\\Spiele\\Downloads\r\n"));
    assertEquals(Path.of("C:\\Users\\Jörg\\Downloads"),
        DownloadFolders.parseShellOutput("C:\\Users\\Jörg\\Downloads\r\n"));
  }

  @Test
  void unusableShellOutputGivesNothing() {
    assertNull(DownloadFolders.parseShellOutput(""));
    assertNull(DownloadFolders.parseShellOutput("\r\n"));
    assertNull(DownloadFolders.parseShellOutput("New-Object : Retrieving the COM class factory failed\r\nAt line:1"));
  }

  @Test
  void readsTheXdgDownloadFolder() {
    String text = """
        # written by xdg-user-dirs-update
        XDG_DESKTOP_DIR="$HOME/Schreibtisch"
        XDG_DOWNLOAD_DIR="$HOME/Downloads"
        """;
    assertEquals(HOME.resolve("Downloads"), DownloadFolders.parseUserDirs(text, HOME));
    assertEquals(Path.of("/mnt/data/Downloads"),
        DownloadFolders.parseUserDirs("XDG_DOWNLOAD_DIR=\"/mnt/data/Downloads\"", HOME));
    assertEquals(HOME, DownloadFolders.parseUserDirs("XDG_DOWNLOAD_DIR=\"$HOME\"", HOME));
  }

  @Test
  void unusableXdgEntriesGiveNothing() {
    assertNull(DownloadFolders.parseUserDirs("XDG_DESKTOP_DIR=\"$HOME/Desktop\"", HOME));
    assertNull(DownloadFolders.parseUserDirs("XDG_DOWNLOAD_DIR=\"Downloads\"", HOME));
  }

  @Test
  void systemFolderAlwaysExists() {
    for (OperatingSystem os : OperatingSystem.values()) {
      assertTrue(Files.isDirectory(DownloadFolders.system(os)), os.name());
    }
  }

  @Test
  void rememberedFolderWinsWhileItExists(@TempDir Path chosen) {
    assertEquals(chosen, DownloadFolders.preferred(chosen.toString(), OperatingSystem.LINUX));
    Path system = DownloadFolders.system(OperatingSystem.LINUX);
    assertEquals(system, DownloadFolders.preferred("", OperatingSystem.LINUX));
    assertEquals(system, DownloadFolders.preferred(chosen.resolve("gone").toString(), OperatingSystem.LINUX));
  }
}
