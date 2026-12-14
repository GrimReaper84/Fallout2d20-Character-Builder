package de.fallout2d20.charbuilder.persistence;

import de.fallout2d20.charbuilder.model.character.Attribute;
import de.fallout2d20.charbuilder.model.character.Skill;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NonNull;

/**
 * The answers to the {@link MigrationQuestions}. A skill without a source counts as a free Tag; a trait or perk
 * without attributes keeps the ones it has.
 *
 * @param tagSources source of each asked Tag skill
 * @param traitAttributes chosen attributes per trait id (Gifted)
 * @param perkAttributes chosen attributes per perk id, one per rank (Intense Training)
 */
public record MigrationChoices(@NonNull Map<Skill, TagSource> tagSources,
    @NonNull Map<String, List<Attribute>> traitAttributes, @NonNull Map<String, List<Attribute>> perkAttributes) {

  public static final @NonNull MigrationChoices NONE = new MigrationChoices(Map.of(), Map.of(), Map.of());

  public MigrationChoices {
    tagSources = Map.copyOf(tagSources);
    traitAttributes = Map.copyOf(traitAttributes);
    perkAttributes = Map.copyOf(perkAttributes);
  }
}
