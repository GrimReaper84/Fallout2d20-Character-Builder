package de.fallout2d20.charbuilder.persistence;

import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * What the old app did not store and the migration of an imported character has to ask
 * ({@link LegacyMigration#questions}).
 *
 * @param tags imported Tag skills that may come from more than one source
 * @param originExtraTags how many of them must be the origin's extra Tag (0 or 1)
 * @param perkTags how many of them must come from Tag! (one per rank)
 * @param traits traits with attribute choices
 * @param perks perks with one attribute per rank
 */
public record MigrationQuestions(@NonNull List<TagQuestion> tags, int originExtraTags, int perkTags,
    @NonNull List<AttributeQuestion> traits, @NonNull List<AttributeQuestion> perks) {

  public MigrationQuestions {
    tags = List.copyOf(tags);
    traits = List.copyOf(traits);
    perks = List.copyOf(perks);
  }

  /** Whether there is nothing to ask. */
  public boolean isEmpty() {
    return tags.isEmpty() && traits.isEmpty() && perks.isEmpty();
  }
}
