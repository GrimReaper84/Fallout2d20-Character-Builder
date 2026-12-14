package de.fallout2d20.charbuilder.persistence;

import de.fallout2d20.charbuilder.model.character.Skill;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * An imported Tag skill whose source has to be chosen for the migration.
 *
 * @param options the sources possible for the skill, {@link TagSource#FREE} first
 */
public record TagQuestion(@NonNull Skill skill, @NonNull List<TagSource> options) {

  public TagQuestion {
    options = List.copyOf(options);
  }
}
