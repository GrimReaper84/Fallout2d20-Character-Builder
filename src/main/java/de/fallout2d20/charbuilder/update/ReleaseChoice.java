package de.fallout2d20.charbuilder.update;

import org.jspecify.annotations.Nullable;

/**
 * The files of a release offered for the running platform: its installer and its portable zip, each missing if the
 * release has none for the platform. {@code installed} tells which kind the running program is, to preselect it.
 */
public record ReleaseChoice(@Nullable ReleaseFile installer, @Nullable ReleaseFile portable, boolean installed) {

  /**
   * The file of the running kind; the other kind if the release lacks it.
   *
   * @return {@code null} if there is nothing to offer: only the release page remains
   */
  public @Nullable ReleaseFile preselected() {
    if (installed) {
      return installer != null ? installer : portable;
    }
    return portable != null ? portable : installer;
  }
}
