package de.fallout2d20.charbuilder.persistence;

import de.fallout2d20.charbuilder.model.character.Attribute;
import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * Attributes a trait or perk raises, to choose for the migration because the old app did not store them: Gifted's
 * two (CRB p. 56), or one per rank of Intense Training (CRB p. 66).
 *
 * @param id catalog id of the trait or perk
 * @param name its name, as in the book
 * @param count how many attributes to choose
 * @param distinct whether they must be different attributes (Gifted)
 * @param known the choices already stored, as a suggestion
 */
public record AttributeQuestion(@NonNull String id, @NonNull String name, int count, boolean distinct,
    @NonNull List<Attribute> known) {

  public AttributeQuestion {
    known = List.copyOf(known);
  }
}
