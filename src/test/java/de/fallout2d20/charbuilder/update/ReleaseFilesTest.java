package de.fallout2d20.charbuilder.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReleaseFilesTest {

  private static final String DOWNLOADS =
      "https://github.com/GrimReaper84/Fallout2d20-Character-Builder/releases/download/v1.6.0/";
  private static final String SHA = "1b859bd0c9c1b950fde83817a0efe943d22c83eec61a90854eb9da1dbf47245b";
  /** The file names the release workflow builds (here for 1.6.0). */
  private static final List<String> NAMES = List.of("fallout2d20-character-builder_1.6.0_amd64.deb",
      "Fallout2d20CharacterBuilder-1.6.0-linux.zip", "Fallout2d20CharacterBuilder-1.6.0-mac-aarch64.zip",
      "Fallout2d20CharacterBuilder-1.6.0-win.zip", "Fallout2d20CharacterBuilder-1.6.0.dmg",
      "Fallout2d20CharacterBuilder-1.6.0.msi");

  static String asset(String name, String url, String digest) {
    return "{\"name\": \"" + name + "\", \"size\": 50331648, \"browser_download_url\": \"" + url
        + "\", \"digest\": " + (digest == null ? "null" : "\"" + digest + "\"") + "}";
  }

  static String releaseAssets() {
    return "[" + String.join(", ", NAMES.stream().map(name -> asset(name, DOWNLOADS + name, "sha256:" + SHA))
        .toList()) + "]";
  }

  private static JsonNode json(String text) throws Exception {
    return new ObjectMapper().readTree(text);
  }

  private static ReleaseChoice pick(String osName, String arch, boolean installed) throws Exception {
    return ReleaseFiles.pick(json(releaseAssets()), Installation.of(osName, arch, installed ? "/opt/app" : null));
  }

  private static String name(ReleaseFile file) {
    assertTrue(file != null);
    return file.name();
  }

  @Test
  void windowsGetsMsiAndWinZip() throws Exception {
    ReleaseChoice choice = pick("Windows 11", "amd64", true);
    assertEquals("Fallout2d20CharacterBuilder-1.6.0.msi", name(choice.installer()));
    assertEquals("Fallout2d20CharacterBuilder-1.6.0-win.zip", name(choice.portable()));
    assertSame(choice.installer(), choice.preselected());
  }

  @Test
  void linuxGetsDebAndLinuxZip() throws Exception {
    ReleaseChoice choice = pick("Linux", "amd64", false);
    assertEquals("fallout2d20-character-builder_1.6.0_amd64.deb", name(choice.installer()));
    assertEquals("Fallout2d20CharacterBuilder-1.6.0-linux.zip", name(choice.portable()));
    assertSame(choice.portable(), choice.preselected());
  }

  @Test
  void appleSiliconGetsDmgAndMacZip() throws Exception {
    ReleaseChoice choice = pick("Mac OS X", "aarch64", true);
    assertEquals("Fallout2d20CharacterBuilder-1.6.0.dmg", name(choice.installer()));
    assertEquals("Fallout2d20CharacterBuilder-1.6.0-mac-aarch64.zip", name(choice.portable()));
  }

  @Test
  void platformsWithoutBuildsGetNothing() throws Exception {
    assertNull(pick("Mac OS X", "x86_64", true).preselected());
    assertNull(pick("Linux", "aarch64", false).preselected());
    assertNull(pick("FreeBSD", "amd64", false).preselected());
  }

  @Test
  void checksumAndProjectAddressAreRequired() throws Exception {
    Installation windows = Installation.of("Windows 11", "amd64", null);
    String msi = "Fallout2d20CharacterBuilder-1.6.0.msi";
    assertNull(ReleaseFiles.pick(json("[" + asset(msi, DOWNLOADS + msi, null) + "]"), windows).preselected());
    assertNull(ReleaseFiles.pick(json("[" + asset(msi, DOWNLOADS + msi, "md5:abc") + "]"), windows).preselected());
    assertNull(ReleaseFiles.pick(json("[" + asset(msi, "https://example.com/" + msi, "sha256:" + SHA) + "]"),
        windows).preselected());
  }

  @Test
  void missingKindFallsBackToTheOther() throws Exception {
    String zip = "Fallout2d20CharacterBuilder-1.6.0-win.zip";
    ReleaseChoice choice = ReleaseFiles.pick(json("[" + asset(zip, DOWNLOADS + zip, "sha256:" + SHA) + "]"),
        Installation.of("Windows 11", "amd64", "C:\\app.exe"));
    assertNull(choice.installer());
    assertEquals(zip, name(choice.preselected()));
  }

  /** The name becomes the saved file, so it has to be plain and the last part of the address. */
  @Test
  void onlyPlainNamesFromTheirOwnAddress() throws Exception {
    Installation windows = Installation.of("Windows 11", "amd64", null);
    for (String name : List.of("C:x.msi", "x.msi:stream.msi", "..msi", "a b.msi")) {
      assertNull(ReleaseFiles.pick(json("[" + asset(name, DOWNLOADS + name, "sha256:" + SHA) + "]"), windows)
          .preselected(), name);
    }
    String msi = "Fallout2d20CharacterBuilder-1.6.0.msi";
    assertNull(ReleaseFiles.pick(json("[" + asset(msi, DOWNLOADS + "other.msi", "sha256:" + SHA) + "]"), windows)
        .preselected());
  }
}
