# Laser projection — 1.5.5

Owner41836: laser appears to change angle/break instead of following the barrel; original BODYCRAFT also shows it.

## Root cause

BODYCRAFT's TaczLaserDotMixin cancels native taczlights capture in arena mode and feeds LaserDots. The separate native centerOnScreen issue is **not active** here. LaserDots previously combined an unwarped hand-model emitter with a lens-warped world hit and joined them with one straight screen-space chord. Thus the apparent laser axis depended on hit distance and on bodycam lens/motion. Six bundled attachment models have no beam-local yaw/pitch correction (nightstick root has roll180); no model coordinates were changed.

## Fix

Keep hands and accepted weapon/optic rendering unchanged. Invert the exact FieldLens radial + frame-shift + rolling-shear transform at the hand emitter and its local barrel tangent before world tracing. This produces one physical straight ray whose displayed origin/tangent match the visible attachment. Trace that ray against the world, then project 32 uniformly spaced unwarped-NDC samples through the same recorded-lens mapping. A fisheye can produce a smooth curve, but no mismatched endpoint/chord kink. With no recorded lens, retain the one-segment path. Dot and ray share one world hit and existing occlusion check. Third-person world rendering, IR/native fallback, recoil1.5.4, optics1.5.3 and GPU-stage code are unchanged. No extra world pass, texture readback or shader work.

`python3 patches/laser155/build.py --base <verified154-jars> --out <build-dir>` compiles the replacement class and nested records, pins input SHA256, changes only LaserDots.class and version TOML. `patches/unified-deep-line/release.py` packages from the verified1.5.4 pack with1.5.5 notes, preserving every other bundled byte.

Runtime A/B instrumentation is isolated under workspace `research/bodycraft-renaissance-20261129/laser155/`; never ship probe fields/legacy property or the QA addon. Restore all six staged local runtime files after verification. Do not overwrite owner saves/config/options or an actively running game.
