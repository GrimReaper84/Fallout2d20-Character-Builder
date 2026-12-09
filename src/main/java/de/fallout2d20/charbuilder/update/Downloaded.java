package de.fallout2d20.charbuilder.update;

import java.nio.file.Path;
import org.jspecify.annotations.NonNull;

/**
 * The file is in the folder with the published checksum; {@code reused} if it was there already and nothing was
 * downloaded.
 */
public record Downloaded(@NonNull Path file, boolean reused) implements DownloadResult {}
