package de.fallout2d20.charbuilder.persistence;

import com.fasterxml.jackson.databind.JsonNode;
import de.fallout2d20.charbuilder.AppInfo;
import de.fallout2d20.charbuilder.catalog.origin.ExtraTagSkill;
import de.fallout2d20.charbuilder.catalog.origin.OriginCatalog;
import de.fallout2d20.charbuilder.catalog.origin.OriginData;
import de.fallout2d20.charbuilder.catalog.perk.PerkCatalog;
import de.fallout2d20.charbuilder.catalog.perk.PerkChoice;
import de.fallout2d20.charbuilder.catalog.perk.PerkDefinition;
import de.fallout2d20.charbuilder.catalog.trait.TraitCatalog;
import de.fallout2d20.charbuilder.model.character.Abilities;
import de.fallout2d20.charbuilder.model.character.Attribute;
import de.fallout2d20.charbuilder.model.character.CatalogRef;
import de.fallout2d20.charbuilder.model.character.LegacyImport;
import de.fallout2d20.charbuilder.model.character.PerkSelection;
import de.fallout2d20.charbuilder.model.character.PlayerCharacter;
import de.fallout2d20.charbuilder.model.character.Skill;
import de.fallout2d20.charbuilder.model.character.SkillState;
import de.fallout2d20.charbuilder.model.character.TraitSelection;
import de.fallout2d20.charbuilder.model.character.creation.AttributeRules;
import de.fallout2d20.charbuilder.model.character.creation.SkillRules;
import de.fallout2d20.charbuilder.model.character.derived.DerivedStats;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Turns a character imported from the old app into a native one with the same values (issue #4).
 *
 * <p>An import keeps the old file's effective attributes and skill ranks as a {@code LegacyBaseline}, because they
 * already contain the effects of origin, traits and perks (ADR-014). The migration drops the baseline and the
 * imported markers and solves the native parts so that the model's own formulas give exactly the imported values:
 * the attribute allocation takes whatever origin modifier (CRB p. 53, WG p. 14), Gifted (CRB p. 56) and Intense
 * Training (CRB p. 66) do not explain, and a skill's creation ranks whatever its Tag bonus (CRB p. 58) does not. If
 * a skill would need fewer than zero creation ranks (say a Ghoul whose Survival the origin now tags, CRB p. 52), the
 * rest goes into its GM correction, so every value stays exact and the correction is reported. Ranks gained after
 * the import stay advancement ranks; how the imported ones were split between creation and level-ups is unknown and
 * not invented.
 *
 * <p>The candidate is built through the save format ({@link CharacterMapper}), so it is a full, independent copy of
 * everything a save file holds, and the original stays untouched until the caller swaps it in. The values are
 * measured with {@link Abilities} and {@link DerivedStats}, never computed a second time here.
 */
public final class LegacyMigration {

  private static final int REMNANT_LENGTH = 300;
  /** Enough for every skill: only a Tag!-only skill above the cap needs a second correction. */
  private static final int MAX_PASSES = 4;

  private LegacyMigration() {}

  /** What has to be chosen before the character can be converted. */
  public static @NonNull MigrationQuestions questions(@NonNull PlayerCharacter character) {
    Optional<OriginData> origin = character.getOriginData();
    Skill fixedTag = origin.map(OriginData::fixedTagSkill).orElse(null);
    ExtraTagSkill extraTag = origin.map(OriginData::extraTagSkill).orElse(null);
    // Only ranks without a skill: a Tag! taken after the import already names its skill.
    int perkTagRanks = character.getPerks().stream().filter(perk -> choiceOf(perk) == PerkChoice.SKILL)
        .mapToInt(perk -> Math.max(0, perk.rank() - perk.skillChoices().size())).sum();
    List<TagQuestion> tags = new ArrayList<>();
    int extraCandidates = 0;
    for (Skill skill : Skill.values()) {
      if (!character.abilities().skillState(skill).tagged() || skill == fixedTag) {
        continue;
      }
      List<TagSource> options = new ArrayList<>(List.of(TagSource.FREE));
      if (extraTag != null && extraTag.allows(skill)) {
        options.add(TagSource.ORIGIN_EXTRA);
        extraCandidates++;
      }
      if (perkTagRanks > 0) {
        options.add(TagSource.PERK);
      }
      if (options.size() > 1) {
        tags.add(new TagQuestion(skill, options));
      }
    }
    int perkTags = Math.min(perkTagRanks, tags.size());
    List<AttributeQuestion> traits = new ArrayList<>();
    for (TraitSelection trait : character.getTraits()) {
      TraitCatalog.byId(trait.trait().id()).filter(definition -> definition.attributeChoices() > 0)
          .ifPresent(definition -> traits.add(new AttributeQuestion(definition.id(), definition.name(),
              definition.attributeChoices(), true, trait.attributeChoices())));
    }
    List<AttributeQuestion> perks = new ArrayList<>();
    for (PerkSelection perk : character.getPerks()) {
      if (choiceOf(perk) == PerkChoice.ATTRIBUTE) {
        perks.add(new AttributeQuestion(perk.perk().id(), name(perk.perk()), perk.rank(), false,
            perk.attributeChoices()));
      }
    }
    return new MigrationQuestions(tags, extraCandidates > 0 ? 1 : 0, perkTags, traits, perks);
  }

  /** What is still missing or wrong in the answers, in words for the user; empty when the character can be converted. */
  public static @NonNull List<String> missing(@NonNull MigrationQuestions questions,
      @NonNull MigrationChoices choices) {
    List<String> missing = new ArrayList<>();
    long extra = questions.tags().stream()
        .filter(question -> choices.tagSources().get(question.skill()) == TagSource.ORIGIN_EXTRA).count();
    if (extra != questions.originExtraTags()) {
      missing.add("Mark exactly " + questions.originExtraTags() + " Tag skill as Origin, the extra one the origin"
          + " granted (marked now: " + extra + ").");
    }
    long perk = questions.tags().stream()
        .filter(question -> choices.tagSources().get(question.skill()) == TagSource.PERK).count();
    if (perk != questions.perkTags()) {
      missing.add("Mark exactly " + questions.perkTags() + " Tag skill(s) as Tag! perk, the one(s) the perk tagged"
          + " (marked now: " + perk + ").");
    }
    for (AttributeQuestion question : questions.traits()) {
      check(question, choices.traitAttributes().get(question.id()), missing);
    }
    for (AttributeQuestion question : questions.perks()) {
      check(question, choices.perkAttributes().get(question.id()), missing);
    }
    return missing;
  }

  private static void check(@NonNull AttributeQuestion question, @Nullable List<Attribute> chosen,
      @NonNull List<String> missing) {
    if (chosen == null || chosen.size() != question.count()) {
      missing.add("Choose " + question.count() + " attribute(s) for " + question.name() + ".");
    } else if (question.distinct() && new HashSet<>(chosen).size() != chosen.size()) {
      missing.add("Choose different attributes for " + question.name() + ".");
    }
  }

  /**
   * The converted character with the comparison. The choices should be complete ({@link #missing} empty); what is
   * missing keeps the imported state (free Tags, stored attribute choices).
   *
   * @throws SaveFormatException if the copy can not be rebuilt from its data (would be a bug)
   */
  public static @NonNull MigrationResult candidate(@NonNull PlayerCharacter original,
      @NonNull MigrationChoices choices) throws SaveFormatException {
    CharacterData data = CharacterMapper.toData(original, AppInfo.version());
    Optional<OriginData> origin = original.getOriginData();
    Skill fixedTag = origin.map(OriginData::fixedTagSkill).orElse(null);

    Map<String, SkillData> skills = new LinkedHashMap<>();
    Skill extraTag = original.getOriginChoices().tagSkill();
    List<Skill> perkTags = new ArrayList<>();
    for (Skill skill : Skill.values()) {
      SkillState state = original.abilities().skillState(skill);
      TagSource source = choices.tagSources().getOrDefault(skill, TagSource.FREE);
      if (state.tagged() && source == TagSource.ORIGIN_EXTRA) {
        extraTag = skill;
      } else if (state.tagged() && source == TagSource.PERK) {
        perkTags.add(skill);
      }
      boolean freeTag = state.tagged() && source == TagSource.FREE && skill != fixedTag;
      skills.put(skill.id(), new SkillData(freeTag, 0, state.advancementRanks(), state.stagedRanks(),
          state.gmRanks()));
    }
    Map<String, Integer> allocation = new LinkedHashMap<>();
    for (Attribute attribute : Attribute.values()) {
      allocation.put(attribute.id(), 0);
    }
    List<TraitData> traits = original.getTraits().stream().map(trait -> new TraitData(toData(trait.trait()), false,
        ids(choices.traitAttributes().getOrDefault(trait.trait().id(), trait.attributeChoices())))).toList();
    List<PerkData> perks = perks(original, choices, perkTags);
    OriginChoicesData originChoices = new OriginChoicesData(extraTag == null ? null : extraTag.id(),
        original.getOriginChoices().purpose());

    // Pass 1: everything but allocation and creation ranks, to measure what the formulas give on their own.
    PlayerCharacter first = CharacterMapper.toModel(nativeData(data, originChoices, allocation, skills, traits, perks));
    for (Attribute attribute : Attribute.values()) {
      allocation.put(attribute.id(),
          original.abilities().attributeValue(attribute) - first.abilities().attributeValue(attribute));
    }
    // Skills: add what is missing until every rank is the imported one. Most skills need one pass; a skill tagged
    // only by Tag! may need more, because its +2 stops at the cap (CRB p. 73), so a rank does not always rise one
    // for one. Missing ranks become creation ranks; ranks too many first lower those, the rest goes into the GM
    // correction.
    PlayerCharacter converted = first;
    for (int pass = 0; pass < MAX_PASSES; pass++) {
      boolean changed = false;
      for (Skill skill : Skill.values()) {
        int rest = original.abilities().skillRank(skill) - converted.abilities().skillRank(skill);
        if (rest != 0) {
          skills.computeIfPresent(skill.id(), (_, skillData) -> adjusted(skillData, rest));
          changed = true;
        }
      }
      converted = CharacterMapper.toModel(nativeData(data, originChoices, allocation, skills, traits, perks));
      if (!changed) {
        break;
      }
    }
    List<String> corrections = new ArrayList<>();
    for (Skill skill : Skill.values()) {
      int gmRanks = converted.abilities().skillState(skill).gmRanks();
      if (gmRanks != original.abilities().skillState(skill).gmRanks()) {
        int rank = converted.abilities().skillRank(skill);
        corrections.add(skill.displayName() + ": " + (skill == fixedTag ? "the origin now tags it, so " : "")
            + "the regular parts add up to " + (rank - gmRanks) + "; a GM correction of " + signed(gmRanks)
            + " keeps the imported rank " + rank + ".");
      }
    }
    return new MigrationResult(converted, attributes(original, converted), skills(original, converted),
        derived(original, converted), corrections, hints(converted), remnants(original.getLegacyImport()));
  }

  /** A skill's parts with {@code rest} ranks more or fewer: creation ranks first, never below 0, then GM. */
  private static @NonNull SkillData adjusted(@NonNull SkillData skill, int rest) {
    int creationRanks = Math.max(0, skill.creationRanks() + rest);
    int gmRest = rest - (creationRanks - skill.creationRanks());
    return new SkillData(skill.tagged(), creationRanks, skill.advancementRanks(), skill.stagedRanks(),
        skill.gmRanks() + gmRest);
  }

  /** The perks without imported ranks, with the chosen attributes and the Tag! skills. */
  private static @NonNull List<PerkData> perks(@NonNull PlayerCharacter original, @NonNull MigrationChoices choices,
      @NonNull List<Skill> perkTags) {
    List<PerkData> perks = new ArrayList<>();
    int nextTag = 0;
    for (PerkSelection perk : original.getPerks()) {
      List<Attribute> attributes = choices.perkAttributes().getOrDefault(perk.perk().id(), perk.attributeChoices());
      List<Skill> skillChoices = new ArrayList<>(perk.skillChoices());
      if (choiceOf(perk) == PerkChoice.SKILL) {
        // Imported ranks had no skill; the Tag skills chosen for Tag! fill them.
        int open = perk.rank() - skillChoices.size();
        for (int i = 0; i < open && nextTag < perkTags.size(); i++) {
          skillChoices.add(perkTags.get(nextTag++));
        }
      }
      perks.add(new PerkData(toData(perk.perk()), perk.rank(), 0, ids(attributes),
          skillChoices.stream().map(Skill::id).toList(), perk.stagedRanks()));
    }
    return perks;
  }

  /** The character's data with the native parts and without any legacy state. */
  private static @NonNull CharacterData nativeData(@NonNull CharacterData d, @NonNull OriginChoicesData originChoices,
      @NonNull Map<String, Integer> allocation, @NonNull Map<String, SkillData> skills,
      @NonNull List<TraitData> traits, @NonNull List<PerkData> perks) {
    return new CharacterData(d.format(), d.formatVersion(), d.createdWith(), d.savedWith(), d.name(), d.origin(),
        originChoices, d.level(), d.xp(), d.creationComplete(), d.startingLevel(), d.startingTagSkills(), d.books(),
        d.houseRules(), Map.copyOf(allocation), Map.copyOf(skills), traits, perks, d.unlockedRarePerks(),
        d.progression(), d.vitals(), d.startingEquipment(), d.inventoryNotes(), d.weapons(), d.ammunition(),
        d.apparel(), d.items(), d.caps(), d.materials(), d.packItemsAdded(), null, null);
  }

  /** Rule hints of the converted character: soft, they never block (ADR-016). */
  private static @NonNull List<String> hints(@NonNull PlayerCharacter converted) {
    List<String> hints = new ArrayList<>();
    int freeTagsLeft = SkillRules.freeTagsLeft(converted);
    if (freeTagsLeft != 0) {
      int budget = SkillRules.freeTagBudget(converted);
      int chosen = budget - freeTagsLeft;
      hints.add(freeTagsLeft > 0
          ? "Free Tag skills: only " + chosen + " of " + budget + " are chosen (CRB p. 58); the rest stays open."
          : "Free Tag skills: " + chosen + " are chosen, but only " + budget + " are allowed (CRB p. 58).");
    }
    for (Skill skill : Skill.values()) {
      if (converted.abilities().isTagged(skill)) {
        converted.abilities().tagForbiddenBy(skill).ifPresent(trait -> hints.add(skill.displayName()
            + " is tagged, which " + trait.name() + " does not allow."));
      }
    }
    for (Attribute attribute : Attribute.values()) {
      int maximum = AttributeRules.maximum(converted, attribute);
      if (converted.abilities().attributeValue(attribute) > maximum) {
        hints.add(attribute.displayName() + " is above the origin's maximum of " + maximum + ".");
      }
    }
    unresolved(converted, hints);
    return hints;
  }

  private static void unresolved(@NonNull PlayerCharacter converted, @NonNull List<String> hints) {
    CatalogRef origin = converted.getOrigin();
    if (origin != null && OriginCatalog.byId(origin.id()).isEmpty()) {
      hints.add("Origin \"" + origin.displayName() + "\" is not in the supported books and stays unverified.");
    }
    converted.getTraits().stream().filter(trait -> TraitCatalog.byId(trait.trait().id()).isEmpty()).forEach(
        trait -> hints.add("Trait \"" + trait.trait().displayName() + "\" is not in the books and stays unverified."));
    converted.getPerks().stream().filter(perk -> PerkCatalog.byId(perk.perk().id()).isEmpty()).forEach(
        perk -> hints.add("Perk \"" + perk.perk().displayName() + "\" is not in the books and stays unverified."));
  }

  private static @NonNull List<ValueComparison> attributes(@NonNull PlayerCharacter original,
      @NonNull PlayerCharacter converted) {
    List<ValueComparison> rows = new ArrayList<>();
    for (Attribute attribute : Attribute.values()) {
      rows.add(new ValueComparison(attribute.displayName(), original.abilities().attributeValue(attribute),
          converted.abilities().attributeValue(attribute), attributeParts(converted, attribute)));
    }
    return rows;
  }

  /**
   * How an attribute is made up: base, origin modifier and allocation, and the rest as trait and perk bonuses
   * (Gifted, Intense Training) – the value itself comes from {@link Abilities}, so this text can not drift from it.
   */
  private static @NonNull String attributeParts(@NonNull PlayerCharacter character, @NonNull Attribute attribute) {
    int origin = character.getOriginData().map(data -> data.attributeModifier(attribute)).orElse(0);
    int allocation = character.abilities().attributeAllocation(attribute);
    int bonuses = character.abilities().attributeValue(attribute) - Abilities.ATTRIBUTE_BASE - origin - allocation;
    List<String> parts = new ArrayList<>(List.of(Integer.toString(Abilities.ATTRIBUTE_BASE)));
    addPart(parts, origin, "origin");
    addPart(parts, allocation, "allocation");
    addPart(parts, bonuses, "traits/perks");
    return String.join(" ", parts);
  }

  private static @NonNull List<ValueComparison> skills(@NonNull PlayerCharacter original,
      @NonNull PlayerCharacter converted) {
    List<ValueComparison> rows = new ArrayList<>();
    for (Skill skill : Skill.values()) {
      SkillState state = converted.abilities().skillState(skill);
      List<String> parts = new ArrayList<>();
      if (converted.abilities().isTagged(skill)) {
        parts.add(converted.abilities().isTaggedByPerk(skill) && !state.tagged()
            && !converted.abilities().isTaggedByOrigin(skill) ? "Tag!" : "Tag 2");
      }
      addPart(parts, state.creationRanks(), "ranks");
      addPart(parts, state.advancementRanks() + state.stagedRanks(), "level-ups");
      addPart(parts, state.gmRanks(), "GM");
      rows.add(new ValueComparison(skill.displayName(), original.abilities().skillRank(skill),
          converted.abilities().skillRank(skill), parts.isEmpty() ? "0" : String.join(" ", parts)));
    }
    return rows;
  }

  private static void addPart(@NonNull List<String> parts, int value, @NonNull String label) {
    if (value != 0) {
      parts.add((parts.isEmpty() ? (value < 0 ? "−" + -value : Integer.toString(value))
          : (value < 0 ? "− " + -value : "+ " + value)) + " " + label);
    }
  }

  private static @NonNull List<ValueComparison> derived(@NonNull PlayerCharacter original,
      @NonNull PlayerCharacter converted) {
    DerivedStats before = DerivedStats.of(original);
    DerivedStats after = DerivedStats.of(converted);
    List<ValueComparison> rows = new ArrayList<>();
    derivedRow(rows, "HP", before, after, DerivedStats::maxHp);
    derivedRow(rows, "Defense", before, after, DerivedStats::defense);
    derivedRow(rows, "Initiative", before, after, DerivedStats::initiative);
    derivedRow(rows, "Carry weight", before, after, DerivedStats::carryWeight);
    derivedRow(rows, "Melee bonus dice", before, after, DerivedStats::meleeBonusDice);
    derivedRow(rows, "Luck points", before, after, DerivedStats::maxLuckPoints);
    return rows;
  }

  private static void derivedRow(@NonNull List<ValueComparison> rows, @NonNull String name,
      @NonNull DerivedStats before, @NonNull DerivedStats after, @NonNull ToIntFunction<DerivedStats> value) {
    rows.add(new ValueComparison(name, value.applyAsInt(before), value.applyAsInt(after), ""));
  }

  /** The legacy fields no feature took over, as "field: content", shortened. */
  private static @NonNull List<String> remnants(@Nullable LegacyImport legacy) {
    if (legacy == null) {
      return List.of();
    }
    List<String> remnants = new ArrayList<>();
    for (Map.Entry<String, JsonNode> field : legacy.payload().properties()) {
      String content = field.getValue().toString();
      remnants.add(field.getKey() + ": " + (content.length() > REMNANT_LENGTH
          ? content.substring(0, REMNANT_LENGTH) + "…" : content));
    }
    return remnants;
  }

  private static @Nullable PerkChoice choiceOf(@NonNull PerkSelection perk) {
    return PerkCatalog.byId(perk.perk().id()).map(PerkDefinition::choice).orElse(null);
  }

  private static @NonNull String name(@NonNull CatalogRef perk) {
    return PerkCatalog.byId(perk.id()).map(PerkDefinition::name).orElse(perk.displayName());
  }

  private static @NonNull CatalogRefData toData(@NonNull CatalogRef ref) {
    return new CatalogRefData(ref.id(), ref.legacyName());
  }

  private static @NonNull List<String> ids(@NonNull List<Attribute> attributes) {
    return attributes.stream().map(Attribute::id).toList();
  }

  private static @NonNull String signed(int value) {
    return value > 0 ? "+" + value : "−" + -value;
  }
}
