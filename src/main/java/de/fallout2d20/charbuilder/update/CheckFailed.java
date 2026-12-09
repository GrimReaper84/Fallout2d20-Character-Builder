package de.fallout2d20.charbuilder.update;

import org.jspecify.annotations.NonNull;

/** GitHub could not be asked or gave no usable answer; {@code reason} says why, in words for the user. */
public record CheckFailed(@NonNull String reason) implements UpdateCheckResult {}
