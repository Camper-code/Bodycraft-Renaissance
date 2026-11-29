# Unified Deep Line / Renaissance 1.4.4

Target: the exact BODYCRAFT 1.4.1 distributed JAR, SHA-256
`cdc906d20402e6101fc8bb7051b1d100a19e107b868814d05a523a01815fc5b0`.
The upstream repository does not contain original mod source. This is an original,
hash-guarded ASM patch and a small Java adapter, **not** a claim to have recovered a
reproducible upstream source build. Credits/assets/original gameplay code remain upstream's.

## Player-facing behavior

- One Deep Line run, no operation selector. Other unrelated game modes are unchanged.
- Six peer sector types: Trenches; Rooms and trenches; High-rise; Bunker; Metro; Favela.
- Shuffled bag over the six types, not four operations. Equal chance per type, no
  duplicate until the bag is exhausted; no adjacent repeat when refilling.
- Run length remains 1–5. Difficulty and combat progression are retained.
- Bunker/Metro/Favela each have one name/code, with no upper/machine/command,
  station/tunnel/depot or bottom/middle/top **sector categories**.
- Geometry size/plan variation is selected per sector, independently of run position.
  Bunker modules from all three themes are combined into a single shuffled pool.
  A bunker is still one multi-floor map, not three sequential stage maps.
- Extraction and the separate final boss bunker remain unchanged. The boss bunker
  is not an additional randomly chosen sector type.
- Internal upstream `DeepOperation` enum values remain compatibility adapters for
  existing generator/combat/network code, not player-selectable operations.
- The operation packet action is ignored server-side. Old JVM operation overrides
  no longer affect the unified schedule.

## Build

Java 21+ and Python 3.9+. Build inputs/dependencies are SHA-256 pinned; wrong
upstream versions fail before modification. Output timestamps/order are fixed.

```sh
JAVA_HOME=/path/to/jdk python3 patches/unified-deep-line/build.py \
  /path/to/bodycraft-neoforge-1.21.1-1.4.1.jar \
  --out /tmp/bodycraft-renaissance.jar
```

The adjacent build JSON records all modified entries. Build now requires `--game-classpath /path/to/mapped-neoforge-classpath.txt` for the original QoL companion classes (Minecraft1.21.1/NeoForge21.1.267, same runtime dependencies as the baseline). Use `--green-tablet --version 1.4.4` for the current green edition, including common logo subtitle and fork changelog API.
Unrelated classes/assets are preserved. The pack's mods-lock SHA must be updated
when distributing this JAR, retaining the original filename for safe replacement.

## Verification

`tests/SectorsTest.java` exercises seeded schedules, bag boundaries, equal type
frequency, missing-template behavior, the run adapter, unified codes, independent
geometry variation and preservation of the final boss code.

```sh
javac --release 21 -cp /tmp/bodycraft-renaissance.jar -d /tmp/renaissance-tests \
  patches/unified-deep-line/tests/SectorsTest.java
java -Xverify:all -cp /tmp/renaissance-tests:/tmp/bodycraft-renaissance.jar SectorsTest
```

`tests/RuntimeQa.java` is a separate NeoForge test addon. Run it **only in a copied
instance/world**. Never ship this addon: it generates maps, starts a round and
teleports its synthetic player to test extraction. It proves all six generators
inside actual Minecraft, checks menu widgets and saves screenshots. QA flags are
opt-in `-Drenaissance.qa=true`; forced type uses `-Drenaissance.qa.type=0..5`.
Normal gameplay does not set them.

Runtime acceptance and artifact hashes are recorded in
`docs/unified-deep-line/LEDGER.md`. A built JAR alone is not runtime acceptance.
