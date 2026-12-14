package de.fallout2d20.charbuilder.persistence;

import org.jspecify.annotations.NonNull;

/**
 * Where a Tag skill of an imported character comes from. The old app only stored that a skill was tagged; the model
 * keeps the sources apart (free Tags count against the budget, the origin's extra Tag and Tag! do not).
 */
public enum TagSource {
  /** One of the free Tag skills of creation (CRB p. 58), Educated's extra one included (CRB p. 56). */
  FREE("Free Tag"),
  /** The extra Tag skill the origin grants (Brotherhood Initiate CRB p. 51, Vault Dweller CRB p. 57). */
  ORIGIN_EXTRA("Origin"),
  /** The skill chosen with a perk such as Tag! (CRB p. 73). */
  PERK("Tag! perk");

  private final @NonNull String label;

  TagSource(@NonNull String label) {
    this.label = label;
  }

  @Override
  public @NonNull String toString() {
    return label;
  }
}
