package de.fallout2d20.charbuilder.update;

import org.jspecify.annotations.NonNull;

/** The latest release is newer than the running version; {@code pageUrl} is its release page. */
public record UpdateAvailable(@NonNull AppVersion current, @NonNull AppVersion latest, @NonNull String pageUrl)
    implements UpdateCheckResult {}
