package de.fallout2d20.charbuilder.update;

import org.jspecify.annotations.NonNull;

/** No release is newer than the running version (which may itself be newer, in a development build). */
public record UpToDate(@NonNull AppVersion current) implements UpdateCheckResult {}
