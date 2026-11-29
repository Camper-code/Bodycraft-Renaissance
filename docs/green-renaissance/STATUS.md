# Green Renaissance 1.4.2 — 2026-11-29

## Acceptance
Green primary palette across tablet, menus, HUD/map and themed loading UI; retain red camera REC dot. RENAISSANCE below common BODYCRAFT logos in game and existing M1 launcher, and README subtitle. Publish actual update with fork changelog, fix manifest rejection, install via launcher without changing saves.

## Done
- Reproducible pinned ASM patch over upstream 1.4.1; unified six-sector behavior retained. Jar SHA256 e9df20082398834fbf02d985f6286e2a1aab66657c3dcb7dcc27cd32d4924843.
- 220016 adapter checks passed. Isolated M4 actual Minecraft/NeoForge launch: 6/6 generators, menu, live combat and extraction transition passed. Screenshots visually reviewed: green tablet/RENAISSANCE subtitle and green sector HUD, camera REC remains red. Proof directory contains actual screenshots/log. This is not a claim of gameplay QA on M1.
- Numeric manifest/mod version 1.4.2; release tag v1.4.2. Both the manifest version AND packaged jar filename must agree: bodycraft-neoforge-1.21.1-1.4.2.jar (and mods-lock.json entry). Prerelease-like strings are rejected by launcher and changelog parser.
- M1 launcher existing universal 2.0.8 patched reversibly: fork history endpoint, green CSS, six logo subtitles. Ad-hoc codesign verified. Fixed Retina hero bug: the CSS embed immediately precedes PNG bytes; stop at final CSS closing brace, NOT the first control byte (that consumed the first six PNG header bytes). All 18 real embedded PNGs from both slices are byte-identical to original.
- Launcher binary installed SHA256 25f80c50965b7400f26c8aabd8329850eb13fcfe8c9c78103234805bc9b3bccf. Original app backup: ~/Library/Application Support/BODYCRAFT/backups/green-tablet-r3-20261129/BODYCRAFT Launcher.app.
- Published final ZIP SHA256 770c360b8a82c5a74d318cd507c8ed7834e3544125f2c58d5d4b65fc843474c9, 23339613 bytes. GitHub URL: https://github.com/Camper-code/Bodycraft-Renaissance/releases/tag/v1.4.2 . Numeric tag resolves to source commit15915dc9d404e0aa07afbf9f92a037120a21f559.
- Native M1 installer succeeded with `BodyCraftLauncher --install-into "$HOME/Library/Application Support/minecraft"`: downloaded/verified/unpacked, mods, loader, map+profile, 100% Ready to play, exit0. `--install` is NOT a supported flag; it only opens GUI. Initial failed compatibility attempts did not modify live instance; after jar rename, an immediately cached GitHub asset still failed, next fresh fetch succeeded.
- Actual installed instance: ~/Library/Application Support/minecraft/instances/BodyCraft-NeoForge; marker version1.4.2, profile8db3de2446b340308c8c2b86903305c8 retained. Exactly one bodycraft jar, SHA matches runtime-tested bytes. All59 existing save files match pre-install hashes.
- Backup for this install: ~/Library/Application Support/BODYCRAFT/backups/pre-green-142-20261129; prior full instance backup also retained.
- Existing app reopened. M1 screen capture API cannot capture its display in this SSH session; do not claim screenshot/UI pixel proof on M1. Broken asset fix verified by exact original PNG preservation, installer verified through actual native backend.

## Changelog refresh
Old empty launcher history cache was backed up and fetch timestamp expired after numeric release publication so next load retrieves v1.4.2. Verify resulting cache rather than claiming from publication alone.

## Verified completion
- M1 actual native launcher history fetch2026-11-29T12:32:41.058695+01:00 contains version1.4.2, title “Bodycraft Renaissance 1.4.2 — Green Renaissance”. Changelog delivery verified through launcher's own persisted cache, not just GitHub.
- Owner's Minecraft process was present after installation; left untouched. Own isolated M4 QA game stopped.
- No remaining required blockers. M1 pixel screenshot verification remains unavailable from SSH; do not confuse exact PNG/installer/cache evidence with it.

## Superseding follow-up 41519 — 1.4.3 ready; installation BLOCKED
- Owner screenshot revealed primary button hover remained red (normal state was green). JVM encodes -29810 / FFFF8B8E with SIPUSH, not LDC; palette previously rewrote only LDC. Both encodings now mapped. No change to REC or game logic.
- Actual 1.4.3 isolated M4 QA explicitly focuses Start match before rendering; menu-hover143.png visually reviewed: highlight is green. All6 generators, combat and transition pass again. Native bytecode confirms hover value -7213910, normal value -12010123.
- Published latest v1.4.3 at source cacd823; jar2481ac9607875a25cfb7c831d6e28700c95b5e5da06494867e3e34c3aaad911c, packfedbca13c5a728e0b14bd65253617ef4c66a973ed2bf3a1377d249fa1bfeb26d (23339583bytes).
- M1 native installer reached update fetch and correctly refused: “BODYCRAFT is running. Save and close Minecraft before updating it”. No bypass/no forced game termination. Installed version remains1.4.2. Do NOT claim 1.4.3 installed.
- Owner action/resume: save+close Minecraft, then rerun supported --install-into against existing Minecraft root. Verify single1.4.3jar and above SHA, marker1.4.3, world preservation. Original59 save hashes no longer authoritative for current user play; take fresh snapshot before next install.
