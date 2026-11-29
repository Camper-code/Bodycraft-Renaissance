# Renaissance 1.5.3 — faster geometric optics on Apple Silicon

- Replaces the full-scene geometry shader with hardware instancing only while aiming. HIP uses the ordinary single-instance draw. Still one CPU world submission and one output/depth surface; no digital upscale or second full-scene image.
- Actual M1 same-scene measurements improve HIP from about27 to71FPS and ADS4.5x from24 to52FPS at2560×1502. Results depend on scene/resolution.
- Retains calibrated24scope/37mode profiles, accepted standard10x, native ocular/thermal shading, bodycam compensation and expanded weapon pivot.
- Existing one-frame aperture-capture edge limitation remains during abrupt motion.

Separate Renaissance instance/profile. Existing saves/settings and original BODYCRAFT preserved. Update all co-op clients. Original BODYCRAFT by MrStiv2 / Artem; original credits retained.
