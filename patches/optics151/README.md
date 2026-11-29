# Geometry optics 1.5.1 — verified

One CPU `LevelRenderer.renderLevel` submission. A geometry shader emits the submitted triangles to normal and scope-projection layers of a layered framebuffer. Magnification is applied to clip-space geometry before clipping/rasterization; the scope is NOT an enlarged crop of the ordinary framebuffer. The ocular shader samples the independently rasterized layer at 1:1 density, with the original stencil, tint, reticle and vision modes.

GPU geometry/raster work and framebuffer memory increase. No second CPU traversal, entity update or camera render. This is not zero-cost rendering. Existing world frustum culling remains conservative for the narrower magnified view.

Vanilla shader linking and Veil dynamic relinking both receive the geometry stage. Veil's merged recompile method is connected by a validated mixin post-apply ASM hook, without editing/disabling Veil. A failed shader extension relinks its original vertex shader and disables optical projection. FieldLighting collects light data once; the zoom layer reuses its shader/uniforms with the corresponding inverse projection. The end-of-lens reset clears lens captures only; thermal state resets once at the start of the frame, preserving heat data when two lens hooks run. Thermal masks reuse the already collected entity vertices, with layer-1 depth and zoom projection.

Native launcher requires three-component semver, e.g. 1.5.0 or 1.5.1. Do not publish the rejected digital prototype.

Runtime proof: 331 engine assertions, 11 representative views (5 magnified modes plus red-dot/iron/HIP/ADS transitions), 11-frame moving 10x sequence; thermal visible target 58846 hot pixels, opaque wall 0; disabled-config fallback stops layered rendering. Independent GL proof: 1048576 bytes match direct10x reference, 0 mismatches. Test addons are not shipped. No measured CPU/FPS improvement or M1 gameplay claim.
