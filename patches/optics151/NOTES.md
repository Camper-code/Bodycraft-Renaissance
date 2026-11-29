# Renaissance 1.5.1 — geometry optics and hybrid weapon pivot

- Magnified optics now zoom only inside the physical lens. The surrounding view retains its normal field of view. Fine detail is rasterized at the magnified projection, not enlarged from the ordinary image; fractional lens movement uses 1:1 filtered sampling.
- Scope magnification follows the selected attachment and zoom setting. The original ocular stencil, reticle, distortion, tint and night/thermal vision remain in use. Iron sights and non-magnifying red dots retain their previous behavior.
- Hip turning begins around the gun's centre; beyond roughly 3°, the torso smoothly takes over additional rotation while the gun-centre contribution approaches 4°. Full ADS and reload pivot behavior stay unchanged. The lower/right/farther hip hold and doubled ADS deadzone from 1.5.0 are retained.

Rendering note: one CPU world submission, geometry-shader replication into two projections. GPU geometry/raster work and framebuffer memory increase; this is not zero-cost rendering. No claim of measured CPU/FPS improvement. The existing lighting/exposure settings and ballistics are unchanged. Tested against the shipped NeoForge/Veil profile. Original BODYCRAFT by MrStiv2 / Artem; TaCZ credits and licenses preserved.
