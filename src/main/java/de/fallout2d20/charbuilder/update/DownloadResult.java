package de.fallout2d20.charbuilder.update;

/** The outcome of a {@link Download}. */
public sealed interface DownloadResult permits Downloaded, DownloadFailed, DownloadCancelled {}
