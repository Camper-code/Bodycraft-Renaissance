# Renaissance 1.5 handling patch

Incremental pinned148 JAR adapter; normal source is upstream binary-only.
Run from repository root: `python3 patches/hip150/build.py`.
Requires existing Java21, NeoForge compile classpath and ASM cached under `/tmp/bodycraft-runtime` and `/tmp/bodycraft-tools`. The script verifies baseline148 SHA before touching the output.

- `Patch149.java` doubles the two ADS bounds in BodyMotion; hip bounds and spring response unchanged.
- `GunPivot.java` applies a lower/right/farther camera-relative hip hold with the renderer pre-model translation (-.08,+.12,-.35), replacing (0,-.08,0). These are renderer coordinates, not Minecraft world-axis directions. Smooth ADS fade and reload exclusions retained; no model rescaling or ballistics edits.
- See `docs/vanilla-block-light/LEDGER.md` and workspace research `bodycraft-renaissance-20261129/hip150` for actual runtime, visual and delivery proof. Do not distribute QA addons.
