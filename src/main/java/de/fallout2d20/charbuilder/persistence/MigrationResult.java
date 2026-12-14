package de.fallout2d20.charbuilder.persistence;

import de.fallout2d20.charbuilder.model.character.PlayerCharacter;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * A converted character and what the migration did to get it ({@link LegacyMigration#candidate}).
 *
 * @param converted the native character, independent of the original
 * @param attributes S.P.E.C.I.A.L. before and after
 * @param skills skill ranks before and after
 * @param derived derived values before and after
 * @param corrections skills whose regular parts do not add up to the imported rank, and the GM correction that keeps it
 * @param hints rules the converted character does not meet; soft, the builder shows them but blocks nothing (ADR-016)
 * @param removed the legacy data no feature took over, which the migration removes, as "field: content"
 */
public record MigrationResult(@NonNull PlayerCharacter converted, @NonNull List<ValueComparison> attributes,
    @NonNull List<ValueComparison> skills, @NonNull List<ValueComparison> derived, @NonNull List<String> corrections,
    @NonNull List<String> hints, @NonNull List<String> removed) {

  public MigrationResult {
    attributes = List.copyOf(attributes);
    skills = List.copyOf(skills);
    derived = List.copyOf(derived);
    corrections = List.copyOf(corrections);
    hints = List.copyOf(hints);
    removed = List.copyOf(removed);
  }

  /** Whether every attribute, skill and derived value stayed the same. */
  public boolean valuesKept() {
    return attributes.stream().noneMatch(ValueComparison::differs) && skills.stream().noneMatch(ValueComparison::differs)
        && derived.stream().noneMatch(ValueComparison::differs);
  }
}
