# Fallout 2d20 Character Builder

A desktop character builder for **Fallout: The Roleplaying Game** (Modiphius, 2d20 system). It guides you
through character creation by the book, levels characters up, and keeps track of gear and session values
at the table.

> Unofficial fan project – see [Disclaimer](#disclaimer).

**Ideas, wishes or a bug?** [Open an issue](https://github.com/GrimReaper84/Fallout2d20-Character-Builder/issues) –
feature requests are welcome.

## Features

Supports the **Core Rulebook**, **Winter of Atom** and **Wanderer's Guide**; the last two can be switched on or off
per character.

- **Character creation** step by step: origin, traits, S.P.E.C.I.A.L., Tag skills, perks (perk grid with
  requirements), starting level and equipment packs. Rules are checked as soft hints – nothing blocks you.
- **Advancement** with XP or milestones, plus a **GM free edit** for corrections.
- **Gear:** weapons with target numbers, damage, mods and perk bonuses; ammunition, apparel and armor with Damage
  Resistance per hit location (robots included), items, caps, materials and carry weight.
- **At the table:** HP, Luck points, injuries and notes; several characters open at once, each in its own tab.
- **GM compendium:** every catalog and rule with search, roll tables, a party overview and scavenging.
- **Character sheet** as PDF, and characters saved as JSON files wherever you like.
- **Characters from the old app** import, and Character ▸ Convert Legacy Character… makes them regular ones with the same
  values.
- **Update check** (Help ▸ Check for Updates…) that downloads a new version for you; you install it yourself.

## Roadmap

What is new in each version is on the [Releases](https://github.com/GrimReaper84/Fallout2d20-Character-Builder/releases)
page. Planned next, in roughly this order:

- Bows and other custom weapons that use Athletics and AGI
- Correct Tag skill items for robots, book hints for weapons in the Weapons tab
- **Power Armor**, including the Wanderer's Guide suits

Later, maybe: equipment sets to switch between, a text export, adding compendium entries to a character.
Before the move to Gradle 10: replace the packaging plugin `org.beryx.runtime` 2.0.1, which uses APIs that Gradle 10
removes.
Not planned: other books such as Settler's Guide or Royal Flush.

## Download and installation

Get the latest version from the [Releases](https://github.com/GrimReaper84/Fallout2d20-Character-Builder/releases)
page. Every package brings its own Java runtime – nothing else needs to be installed.

| System | Installer | Portable |
|---|---|---|
| Windows | `.msi` | `…-win.zip` |
| Linux (Debian, Ubuntu, Mint, …) | `.deb` | `…-linux.zip` |
| macOS (Apple Silicon) | `.dmg` | `…-mac-aarch64.zip` |

The packages are not code-signed, so your system may warn you the first time:

- **Windows:** "Windows protected your PC" → *More info* → *Run anyway*. No administrator rights needed.
- **macOS:** right-click the app → *Open*, or allow it under *System Settings → Privacy & Security*.
- **Linux:** `sudo apt install ./fallout2d20-character-builder_<version>_amd64.deb`; the app appears under *Games*.

Portable zip: unpack it anywhere and start `bin/Fallout2d20CharacterBuilder` (`.bat` on Windows).

## For developers

Requires JDK 25.

```bash
./gradlew build      # compile and run the tests
./gradlew run        # start the application (with the Beta menu)
./gradlew jpackage   # installer for the current OS (build/jpackage)
./gradlew runtimeZip # portable zip for the current OS (build/portable)
```

**Beta menu:** development runs show an extra menu with test characters, the legacy import fixtures and every path
of the update check. Release builds never show it; in an IDE add `-Dcharbuilder.beta=src/test/resources`.
`./gradlew generateSamples` recreates the generated samples after a save format change.

**Contributing:** the project is developed with [Claude Code](https://claude.com/claude-code). The rules are part
of the repository: [`CLAUDE.md`](CLAUDE.md), [`.claude/project-rules.md`](.claude/project-rules.md) and
[`DECISIONS.md`](DECISIONS.md). The workflow skills come as plugins from the
[`SkillLibrary`](https://github.com/GrimReaper84/SkillLibrary); Claude Code offers to install them when you trust
the folder.

The rulebooks are the source of truth and stay out of the repository for copyright reasons. Put your own PDFs into
`docs/rulebooks/` (gitignored) as `core_rulebook.pdf`, `winter_of_atom.pdf` and `wanderers_guide.pdf`, then create
the text files with `pdftotext` (poppler-utils):

```bash
for book in core_rulebook winter_of_atom wanderers_guide; do
  pdftotext -enc UTF-8 "$book.pdf" "$book.txt"
  pdftotext -enc UTF-8 -layout "$book.pdf" "${book}_layout.txt"
done
```

Never copy rules text into tracked files: only values, page references and short descriptions in your own words.

**Releasing:** set a plain version (`MAJOR.MINOR.PATCH`) in `gradle.properties`, commit, then push the tag
(`git tag v1.7.0`, `git push origin v1.7.0`). GitHub Actions builds the packages for all three systems and creates
a draft release to review and publish.

## How this project was made

This application was written with extensive AI assistance (Claude Opus 5.5 via Claude Code), guided,
reviewed and tested by the author.

## Disclaimer

This is an unofficial fan project. It is not affiliated with, endorsed, sponsored or approved by Bethesda
Softworks, ZeniMax Media or Modiphius Entertainment. Fallout is a trademark of Bethesda Softworks LLC, a
ZeniMax Media company. Fallout: The Roleplaying Game is published by Modiphius Entertainment.

The program contains no rules text from the books – only game values, page references and short
summaries in our own words. You need the rulebooks to play.

## Credits

The application icon is the "radiation" icon of [Font Awesome Free](https://fontawesome.com) by Fonticons, Inc.,
licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); it was recolored and placed on a dark
background. The buttons of the program use the Font Awesome Free icon font (font files under the
[SIL OFL 1.1](https://openfontlicense.org/), icons under CC BY 4.0) via [Ikonli](https://kordamp.org/ikonli/).

## License

[MIT](LICENSE) © 2026 GrimReaper84
