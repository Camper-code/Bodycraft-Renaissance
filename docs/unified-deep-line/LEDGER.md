# Unified Deep Line — owner 41486

Acceptance: Deep Line has no player-facing operation selector; each sector independently drawn from six equal types (Trenches, Rooms and Trenches, High-rise, Bunker, Metro, Favela). Bunker/Metro/Favela are single procedural sector types, not three sequential named stages. Preserve difficulty/run length, combat, extraction, boss finale and existing saved games. Verify deterministic generator logic, built bytecode, and actual game launch/core UI+generation before release/install claims.

## done
- Existing checkout, branch feat/unified-deep-line. Baseline 1.4.1 jar and bytecode disassembly available in /tmp/bodycraft-game-inspect.
- Original code absent from repository; examining distributed compiled mod. Do not claim decompiled code is original source.

## next
- Inspect client menu, server request normalization, sector scheduling, generators and stage labels.
- Implement reproducible targeted patch and tests; retain original package for rollback.
- Launch isolated test copy, verify all six types and UI. No feed publication until checks pass.

## blocked
- None established yet.

## Implementation / verified 2026-11-29
- Targeted ASM patch + original Java adapter in patches/unified-deep-line. Original upstream source is not supplied.
- Six equal-weight independent types; shuffled six-item bag; count 1–5 retained; old operation pin/selector/action18 disabled.
- Bunker upper/machine/command templates form one mixed pool. Geometry variants no longer follow sector position. Unified Bunker/Metro/Favela HUD names; boss finale preserved.
- 220016 pure adapter/scheduling checks pass on Java21. Every complete shuffled cycle has all six types; 10000 seeds, equal counts30000/type.
- Two independent builds produce identical jar SHA256 0fb9e0b78fd88fa747cdc603de77156f16e01c2a1bc0d438627bab547d76ea02.
- ACTUAL runtime: isolated copied Minecraft1.21.1 / NeoForge21.1.267 instance on KIT's M4, synthetic offline RenaissanceQA player. Owner's M1 game/worlds not used for QA writes.
- All six real generators completed: unified codes0/1/2/110/120/130, player starts, exits and enemy markers present. Mixed bunker generated five internal floors spanning tech/deep/upper templates. Favela exit reachable=true.
- Actual menu widget tree confirms selector absent, run length and difficulty retained. Menu screenshot visually reviewed: aligned full-width difficulty, no blank selector control.
- Normal match start reached phase1 with player in party and spawned guards; real extraction tick advanced from High-rise sector1 to Favela sector2. Transition screenshot visually reviewed; HUD shows Sector2/5 · Favela, no stage suffix.
- Evidence: proof/runtime.txt, proof/menu-preview.jpg, proof/transition-preview.jpg. Full local logs/screenshots /tmp/bodycraft-runtime. Test addon never included in release.
- Pack ZIP testzip, manifest SHA and bundled jar/mods-lock SHA checked. SHA256 25f1dc033deb25a36bce530e06fa16b901e24f091def2763e46ad9ae8281be16, 23341124 bytes.

## next (delivery)
- Commit/push code, publish own r2 release and manifest, verify remote hashes.
- Back up actual M1 instance; install through existing launcher if supported; verify installed artifact and saved-game preservation.

## Delivery complete
- Source commit4d649a5 pushed to main. Own release v1.4.1-renaissance.2 is public/latest, not draft/prerelease. GitHub pack digest matches 25f1dc033deb25a36bce530e06fa16b901e24f091def2763e46ad9ae8281be16.
- Actual M1 fetched public latest manifest and package and verified size/SHA locally.
- Full pre-change backup: ~/Library/Application Support/BODYCRAFT/backups/pre-renaissance2-20261129/instance, plus saved-world hashes.
- Native --install did not perform a headless install (it opened its GUI); stopped that process and used narrow verified replacement instead. This is NOT a claim that CLI installation succeeded.
- Installed from the verified release ZIP: only mods/bodycraft-neoforge-1.21.1-1.4.1.jar and mods-lock.json; updated dry-line-install.json version and mods.sha256, preserving the profile ID. No config/asset/world replacement.
- M1 installed jar SHA matches actual runtime-tested jar: 0fb9e0b78fd88fa747cdc603de77156f16e01c2a1bc0d438627bab547d76ea02. Installed version1.4.1-renaissance.2.
- All59 saved-world files unchanged. A full before/after instance comparison confirms exactly the three intended files differ, no unrelated existing file altered.
- Existing M1 launcher --check-updates exited0 after install; reopened original app. Game runtime proof is from isolated M4 QA, not a claimed M1 gameplay session.
- Isolated QA game stopped. No outstanding required work. Earlier next/block sections are superseded by this completion.
