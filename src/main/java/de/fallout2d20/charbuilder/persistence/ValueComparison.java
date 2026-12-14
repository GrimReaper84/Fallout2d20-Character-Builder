package de.fallout2d20.charbuilder.persistence;

import org.jspecify.annotations.NonNull;

/**
 * One value before and after the migration.
 *
 * @param builtFrom how the converted value is made up, e.g. {@code 5 + 2 origin + 1 allocation}; empty for derived
 *     values
 */
public record ValueComparison(@NonNull String name, int imported, int converted, @NonNull String builtFrom) {

  /** Whether the migration changed the value. */
  public boolean differs() {
    return imported != converted;
  }
}
