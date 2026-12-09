package de.fallout2d20.charbuilder.update;

/** The outcome of an update check ({@link UpdateChecker}), one case per answer the user gets. */
public sealed interface UpdateCheckResult permits UpToDate, UpdateAvailable, UnknownVersion, CheckFailed {}
