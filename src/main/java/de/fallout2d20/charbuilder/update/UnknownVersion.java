package de.fallout2d20.charbuilder.update;

import org.jspecify.annotations.NonNull;

/**
 * The latest release was found, but it can not be compared with the running version, because one of them is no
 * plain {@code major.minor.patch} (such as {@code dev}).
 */
public record UnknownVersion(@NonNull String running, @NonNull String latestTag, @NonNull String pageUrl)
    implements UpdateCheckResult {}
