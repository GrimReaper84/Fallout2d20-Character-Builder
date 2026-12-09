package de.fallout2d20.charbuilder.update;

import org.jspecify.annotations.NonNull;

/** The download did not finish or its checksum did not match; no file was left behind. */
public record DownloadFailed(@NonNull String reason) implements DownloadResult {}
