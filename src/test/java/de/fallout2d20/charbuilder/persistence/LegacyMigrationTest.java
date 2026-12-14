package de.fallout2d20.charbuilder.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.fallout2d20.charbuilder.model.character.*;
import de.fallout2d20.charbuilder.model.character.derived.DerivedStats;
import de.fallout2d20.charbuilder.persistence.legacy.LegacyCharacterImporter;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacyMigrationTest {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
  private static final LegacyCharacterImporter IMPORTER = new LegacyCharacterImporter(CLOCK);

  @Test
  void survivorV2KeepsEveryValueAndLosesEveryLegacyMarker() throws Exception {
    PlayerCharacter legacy = fixture("test-survivor-v2.json");
    MigrationQuestions questions = LegacyMigration.questions(legacy);

    MigrationResult result = LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertTrue(questions.isEmpty(), "a Survivor without choice perks or traits needs no answer");
    assertTrue(result.valuesKept(), () -> differences(result));
    assertSameValues(legacy, result.converted());
    PlayerCharacter converted = result.converted();
    assertFalse(converted.isLegacyImport());
    assertNull(converted.getLegacyImport());
    assertTrue(converted.getTraits().stream().noneMatch(TraitSelection::imported));
    assertTrue(converted.getPerks().stream().allMatch(perk -> perk.importedRanks() == 0));
    assertTrue(converted.abilities().skillState(Skill.REPAIR).tagged());
  }

  @Test
  void v1EducatedKeepsValuesAndHintsAtTheFreeTags() throws Exception {
    PlayerCharacter legacy = fixture("test-v1.json");

    MigrationResult result = LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertTrue(result.valuesKept(), () -> differences(result));
    assertSameValues(legacy, result.converted());
    assertTrue(result.hints().contains("Free Tag skills: only 1 of 4 are chosen (CRB p. 58); the rest stays open."),
        result.hints()::toString);
  }

  @Test
  void originalStaysALegacyCharacter() throws Exception {
    PlayerCharacter legacy = fixture("test-survivor-v2.json");

    LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertTrue(legacy.isLegacyImport());
    assertNotNull(legacy.getLegacyImport());
    assertTrue(legacy.getPerks().stream().allMatch(perk -> perk.importedRanks() == perk.rank()));
  }

  @Test
  void convertedCharacterSavesAndLoadsAsANativeOne(@TempDir Path dir) throws Exception {
    PlayerCharacter legacy = fixture("test-survivor-v2.json");
    PlayerCharacter converted = LegacyMigration.candidate(legacy, MigrationChoices.NONE).converted();
    CharacterStore store = new CharacterStore(CLOCK, "1.7.0");
    Path file = dir.resolve("survivor.json");

    store.save(converted, file);
    PlayerCharacter loaded = store.load(file).character();

    assertFalse(loaded.isLegacyImport());
    assertSameValues(legacy, loaded);
  }

  @Test
  void superMutantModifierIsTakenOutOfTheAllocation() throws Exception {
    PlayerCharacter legacy = legacy("Super Mutant", Map.of("str", 9, "end", 8), "[]", "[]", "{}");

    PlayerCharacter converted = LegacyMigration.candidate(legacy, MigrationChoices.NONE).converted();

    assertEquals(9, converted.abilities().attributeValue(Attribute.STRENGTH));
    assertEquals(2, converted.abilities().attributeAllocation(Attribute.STRENGTH), "9 = 5 + 2 origin + 2");
    assertEquals(1, converted.abilities().attributeAllocation(Attribute.ENDURANCE), "8 = 5 + 2 origin + 1");
  }

  @Test
  void giftedChoicesLowerTheAllocation() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of("agi", 7, "lck", 6), "[\"Gifted\"]", "[]", "{}");
    MigrationQuestions questions = LegacyMigration.questions(legacy);
    MigrationChoices choices = new MigrationChoices(Map.of(),
        Map.of("gifted", List.of(Attribute.AGILITY, Attribute.LUCK)), Map.of());

    MigrationResult result = LegacyMigration.candidate(legacy, choices);

    assertEquals(1, questions.traits().size());
    assertEquals(2, questions.traits().getFirst().count());
    assertTrue(LegacyMigration.missing(questions, choices).isEmpty());
    assertTrue(result.valuesKept(), () -> differences(result));
    assertEquals(1, result.converted().abilities().attributeAllocation(Attribute.AGILITY), "7 = 5 + 1 Gifted + 1");
    assertEquals(0, result.converted().abilities().attributeAllocation(Attribute.LUCK), "6 = 5 + 1 Gifted");
  }

  @Test
  void giftedNeedsTwoDifferentAttributes() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of(), "[\"Gifted\"]", "[]", "{}");
    MigrationQuestions questions = LegacyMigration.questions(legacy);

    assertEquals(List.of("Choose 2 attribute(s) for Gifted."), LegacyMigration.missing(questions,
        MigrationChoices.NONE));
    assertEquals(List.of("Choose different attributes for Gifted."), LegacyMigration.missing(questions,
        new MigrationChoices(Map.of(), Map.of("gifted", List.of(Attribute.LUCK, Attribute.LUCK)), Map.of())));
  }

  @Test
  void intenseTrainingRanksGetAnAttributeEach() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of("per", 7), "[]",
        "[{\"name\": \"Intense Training\", \"rank\": 2}]", "{}");
    MigrationQuestions questions = LegacyMigration.questions(legacy);
    MigrationChoices choices = new MigrationChoices(Map.of(), Map.of(),
        Map.of("intense-training", List.of(Attribute.PERCEPTION, Attribute.PERCEPTION)));

    MigrationResult result = LegacyMigration.candidate(legacy, choices);

    assertEquals(2, questions.perks().getFirst().count());
    assertTrue(result.valuesKept(), () -> differences(result));
    assertEquals(0, result.converted().abilities().attributeAllocation(Attribute.PERCEPTION), "7 = 5 + 2 perk");
  }

  @Test
  void tagPerkSkillIsNoFreeTag() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of(), "[]", "[{\"name\": \"Tag!\", \"rank\": 1}]",
        "{\"Sneak\": {\"tag\": true, \"rank\": 4}, \"Repair\": {\"tag\": true, \"rank\": 3}}");
    MigrationQuestions questions = LegacyMigration.questions(legacy);
    MigrationChoices choices = new MigrationChoices(Map.of(Skill.SNEAK, TagSource.PERK), Map.of(), Map.of());

    MigrationResult result = LegacyMigration.candidate(legacy, choices);

    assertEquals(1, questions.perkTags());
    assertEquals(List.of("Mark exactly 1 Tag skill(s) as Tag! perk, the one(s) the perk tagged (marked now: 0)."),
        LegacyMigration.missing(questions,
        MigrationChoices.NONE));
    assertTrue(LegacyMigration.missing(questions, choices).isEmpty());
    assertTrue(result.valuesKept(), () -> differences(result));
    PlayerCharacter converted = result.converted();
    assertFalse(converted.abilities().skillState(Skill.SNEAK).tagged());
    assertTrue(converted.abilities().isTaggedByPerk(Skill.SNEAK));
    assertEquals(List.of(Skill.SNEAK), converted.getPerks().getFirst().skillChoices());
    assertTrue(converted.abilities().skillState(Skill.REPAIR).tagged());
  }

  @Test
  void tagPerkTakenAfterTheImportAsksNothingAndKeepsTheFreeTags() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of(), "[]", "[]",
        "{\"Repair\": {\"tag\": true, \"rank\": 3}}");
    legacy.advancement().gainMilestoneLevel();
    legacy.addPerkRank(CatalogRef.of("tag"), null, Skill.SNEAK);
    legacy.advancement().apply();

    MigrationQuestions questions = LegacyMigration.questions(legacy);
    MigrationResult result = LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertEquals(0, questions.perkTags());
    assertTrue(questions.tags().isEmpty(), "no imported Tag can come from a Tag! that already names its skill");
    assertTrue(LegacyMigration.missing(questions, MigrationChoices.NONE).isEmpty());
    assertTrue(result.valuesKept(), () -> differences(result));
    assertTrue(result.converted().abilities().skillState(Skill.REPAIR).tagged());
    assertTrue(result.converted().abilities().isTaggedByPerk(Skill.SNEAK));
  }

  @Test
  void tagPerkSkillAboveTheCapKeepsItsRank() throws Exception {
    // Super Mutant skills stop at rank 4 (CRB p. 53); the old file has 5 on the skill chosen for Tag!.
    PlayerCharacter legacy = legacy("Super Mutant", Map.of(), "[]", "[{\"name\": \"Tag!\", \"rank\": 1}]",
        "{\"Sneak\": {\"tag\": true, \"rank\": 5}}");
    MigrationChoices choices = new MigrationChoices(Map.of(Skill.SNEAK, TagSource.PERK), Map.of(), Map.of());

    MigrationResult result = LegacyMigration.candidate(legacy, choices);

    assertTrue(result.valuesKept(), () -> differences(result));
    assertEquals(5, result.converted().abilities().skillRank(Skill.SNEAK));
  }

  @Test
  void originExtraTagMustBeChosen() throws Exception {
    PlayerCharacter legacy = legacy("Brotherhood", Map.of(), "[]", "[]",
        "{\"Science\": {\"tag\": true, \"rank\": 3}, \"Sneak\": {\"tag\": true, \"rank\": 2}}");
    MigrationQuestions questions = LegacyMigration.questions(legacy);
    MigrationChoices choices = new MigrationChoices(Map.of(Skill.SCIENCE, TagSource.ORIGIN_EXTRA), Map.of(),
        Map.of());

    MigrationResult result = LegacyMigration.candidate(legacy, choices);

    assertEquals(List.of(Skill.SCIENCE), questions.tags().stream().map(TagQuestion::skill).toList(),
        "only Science is one of the origin's options");
    assertEquals(List.of("Mark exactly 1 Tag skill as Origin, the extra one the origin granted (marked now: 0)."),
        LegacyMigration.missing(questions, MigrationChoices.NONE));
    assertTrue(result.valuesKept(), () -> differences(result));
    assertEquals(Skill.SCIENCE, result.converted().getOriginChoices().tagSkill());
    assertFalse(result.converted().abilities().skillState(Skill.SCIENCE).tagged());
    assertTrue(result.converted().abilities().isTaggedByOrigin(Skill.SCIENCE));
  }

  /**
   * A real import saved by 1.5.0 (anonymized; also in the Beta menu's legacy list): a Vault Dweller with four Tag
   * skills, one of them the origin's extra one, and Intense Training whose attribute is already known.
   */
  @Test
  void importedVaultDwellerAsksForTheOriginTagSkillAndKeepsItsValues() throws Exception {
    PlayerCharacter imported = new CharacterStore()
        .load(Path.of("src/test/resources/legacy/test-vault-dweller-imported.json")).character();
    MigrationQuestions questions = LegacyMigration.questions(imported);
    // As the wizard offers it: Free Tag preselected, Intense Training's known attribute filled in.
    MigrationChoices choices = new MigrationChoices(Map.of(Skill.MEDICINE, TagSource.ORIGIN_EXTRA), Map.of(),
        Map.of("intense-training", List.of(Attribute.PERCEPTION)));

    assertEquals(List.of(Skill.MEDICINE, Skill.MELEE_WEAPONS, Skill.SCIENCE, Skill.SURVIVAL),
        questions.tags().stream().map(TagQuestion::skill).toList());
    assertEquals(1, questions.originExtraTags());
    assertEquals(0, questions.perkTags());
    assertEquals(List.of(List.of(Attribute.PERCEPTION)),
        questions.perks().stream().map(AttributeQuestion::known).toList());
    assertTrue(LegacyMigration.missing(questions, choices).isEmpty());
    MigrationResult result = LegacyMigration.candidate(imported, choices);
    assertTrue(result.valuesKept(), () -> differences(result));
  }

  @Test
  void onlyOneTagSkillCanComeFromTheOrigin() throws Exception {
    PlayerCharacter legacy = legacy("Vault Dweller", Map.of(), "[]", "[]",
        "{\"Science\": {\"tag\": true, \"rank\": 3}, \"Sneak\": {\"tag\": true, \"rank\": 2}}");
    MigrationQuestions questions = LegacyMigration.questions(legacy);
    MigrationChoices both = new MigrationChoices(
        Map.of(Skill.SCIENCE, TagSource.ORIGIN_EXTRA, Skill.SNEAK, TagSource.ORIGIN_EXTRA), Map.of(), Map.of());

    assertEquals(List.of("Mark exactly 1 Tag skill as Origin, the extra one the origin granted (marked now: 2)."),
        LegacyMigration.missing(questions, both));
  }

  @Test
  void untaggedGhoulSurvivalKeepsItsRankThroughAGmCorrection() throws Exception {
    PlayerCharacter legacy = legacy("Ghoul", Map.of(), "[]", "[]", "{\"Survival\": {\"tag\": false, \"rank\": 1}}");

    MigrationResult result = LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertTrue(result.valuesKept(), () -> differences(result));
    assertTrue(result.converted().abilities().isTaggedByOrigin(Skill.SURVIVAL));
    assertEquals(-1, result.converted().abilities().skillState(Skill.SURVIVAL).gmRanks(), "1 = Tag 2 − 1 GM");
    assertEquals(List.of("Survival: the origin now tags it, so the regular parts add up to 2; a GM correction of −1"
        + " keeps the imported rank 1."), result.corrections());
  }

  @Test
  void remnantsAreListedAndGone() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of(), "[]", "[]",
        "{\"Hacking\": {\"tag\": true, \"rank\": 3}}");

    MigrationResult result = LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertEquals(List.of("unknownSkills: {\"Hacking\":{\"tag\":true,\"rank\":3}}"), result.removed());
    assertNull(result.converted().getLegacyImport());
  }

  @Test
  void ranksGainedAfterTheImportStayAdvancementRanks() throws Exception {
    PlayerCharacter legacy = legacy("Survivor", Map.of(), "[]", "[]", "{\"Sneak\": {\"tag\": true, \"rank\": 3}}");
    legacy.advancement().gainMilestoneLevel();
    legacy.advancement().stageSkillRank(Skill.SNEAK, 1);
    legacy.advancement().apply();

    MigrationResult result = LegacyMigration.candidate(legacy, MigrationChoices.NONE);

    assertTrue(result.valuesKept(), () -> differences(result));
    assertEquals(4, result.converted().abilities().skillRank(Skill.SNEAK));
    assertEquals(1, result.converted().abilities().skillState(Skill.SNEAK).advancementRanks());
    assertEquals(1, result.converted().abilities().skillState(Skill.SNEAK).creationRanks(), "3 = Tag 2 + 1");
  }

  private static void assertSameValues(PlayerCharacter expected, PlayerCharacter actual) {
    for (Attribute attribute : Attribute.values()) {
      assertEquals(expected.abilities().attributeValue(attribute), actual.abilities().attributeValue(attribute),
          attribute.displayName());
    }
    for (Skill skill : Skill.values()) {
      assertEquals(expected.abilities().skillRank(skill), actual.abilities().skillRank(skill), skill.displayName());
    }
    assertEquals(DerivedStats.of(expected), DerivedStats.of(actual));
    assertEquals(expected.getPerks().stream().map(PerkSelection::rank).toList(),
        actual.getPerks().stream().map(PerkSelection::rank).toList());
    assertEquals(expected.gear().getWeapons().size(), actual.gear().getWeapons().size());
    assertEquals(expected.gear().getNotes(), actual.gear().getNotes());
  }

  private static String differences(MigrationResult result) {
    return result.attributes() + " " + result.skills() + " " + result.derived();
  }

  private static PlayerCharacter fixture(String name) throws Exception {
    try (InputStream in = LegacyMigrationTest.class.getResourceAsStream("/legacy/" + name)) {
      assertNotNull(in, name);
      return IMPORTER.importCharacter((ObjectNode) JSON.readTree(in)).character();
    }
  }

  /** A legacy v2 file with the given origin, attributes (others 5), traits, perks and skills (JSON). */
  private static PlayerCharacter legacy(String origin, Map<String, Integer> attributes, String traits, String perks,
      String skills) throws Exception {
    ObjectNode values = JSON.createObjectNode();
    for (String id : List.of("str", "per", "end", "cha", "int", "agi", "lck")) {
      values.put(id, attributes.getOrDefault(id, 5));
    }
    String json = "{\"schemaVersion\": 2, \"name\": \"Test\", \"origin\": \"" + origin + "\", \"level\": 1,"
        + " \"xp\": 0, \"attributes\": " + values + ", \"traits\": " + traits + ", \"perks\": " + perks
        + ", \"skills\": " + skills + "}";
    return IMPORTER.importCharacter((ObjectNode) JSON.readTree(json)).character();
  }
}
