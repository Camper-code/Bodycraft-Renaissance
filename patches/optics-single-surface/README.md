# Single-surface optics — experiment, not a published release

## Current mode3: geometric zoom + complementary fragment clipping

One ordinary world submission and one output/depth surface. No full-scene second layer, magnified scene texture, new zoom framebuffer, pixel upscale or supersampling. Minecraft and its existing bodycam/ocular/thermal effects remain multipass; this does not claim that the whole game renders in one draw.

`LensClipShader` injects a GS and wraps the existing FS. Far triangles emit once. Near the aperture, retain the normal triangle and clip its magnified version against a four-plane guard box in homogeneous clip space. Maximum10output vertices per input triangle (3normal + up to7zoom). Original varyings are interpolated at clip intersections; flat varyings preserve the provoking value. The GS piece flag drives complementary `discard` predicates: zoom survives only inside the fitted aperture; normal geometry survives only outside. Thus no clear-colour holes or duplicated visible regions. Some extra local raster/fragment work remains; this is not free GPU work.

The FS intersects a conservative0.82-radius ellipse with the preceding frame's EXISTING ScopeLensContour nearest-exterior map (one-cell inset). No new stencil/contour pass or pixel readback. The existing ocular shader adds an opaque RGB vignette0.77..0.82, concealing the narrowed boundary without an alpha overlay or extra draw. This deliberately reduces the clear aperture.

### Critical: bodycam coordinates

Bodycam's after-world post-process radially expands the scene BEFORE the physical weapon/ocular is drawn. Ocular AABB/contour coordinates are therefore NOT raw world-buffer coordinates. Clipping directly with them still spills outside the model after bodycam expansion.

Before world rendering, map the captured ocular centre and four cardinal radius points into the bodycam source using the existing `LensGeometry.sample`, plus recorded frame shift. Five scalar CPU mappings/UBO update (begin/end), no CPU geometry traversal. The source ellipse/zoom centre are compressed; `renPhysical` keeps the original ocular coordinates. FS contour lookups use the affine source-ellipse→physical-ellipse mapping. This is a conservative fit approximation, NOT an exact inverse of the full nonlinear bodycam/artifact/shutter mapping. Keep the0.82safety margin and verify actual views if modifying it.

UBO96bytes: optics, source radii, frame, contour rect, contour grid, physical bounds. Hardware texture15 carries the contour. Bind with raw GL and restore active unit: Minecraft1.21.1 GlStateManager has only12cached slots and crashes if asked to bind slot15 through that wrapper. Shader relink integration handles vanilla and Veil. QA-only draw-time source diagnostics are gated by `renaissance.qa`.

## Verification / scope

Actual AppleM4 GPU sparse-wall proof (`LocalClipProof`): candidate1draw / ordinary2D target /2input triangles. Analytic cap260544checked pixels; irregular notched physical contour262144; compressed source/physical-coordinate mask262144. Each independently compared with normal/10x reference images, zero mismatches/holes. Reference renders are test-only, not the candidate pipeline.

Minecraft isolated runtime: baselines plus2.5xACOG,10xstandard and4xthermal, and three moving10x captures. Reviewed6zoomed views: no magnified spill outside the physical model in those views. Runtime checks117successful shader link events, one GS on checked solid shader, non-layered main attachment, one AFTER_LEVEL event/frame. Evidence: workspace research/bodycraft-renaissance-20261129/single-surface/fitted-fragment/REPORT.md.

NOT verified: ownerM1frame timing/performance, every scope configuration, all extreme motion/near-plane cases, nonlinear inverse-lighting reconstruction. Bounds/contour have one-frame latency. Ordinary frustum culling is unchanged. No release/feed/owner installation modified.

## Build

`build.py` accepts the same dependency flags as ../optics151/build.py, using unmodified1.5.0body + originalTaCZ inputs (hash checked). Outputs1.5.2-vertex-experiment; not a release recipe. QA addon is separate and never included in either runtime jar. Use an isolated copied world; never replace an owner's running game for testing.

## Historical experiments

- Modes0/1: literal per-vertex projection / optional source-annulus collapse. Same mesh, no GS. Sparse2-triangle wall counterexample: all vertices outside lens → no zoom. Real Minecraft10x also exposes sparse-mesh tears. `SingleSurfaceProof`, `conditional.vsh`, `probe.py` preserve proof.
- Mode2: optional expanded-domain transition, still topology-limited and not visually accepted.
- First mode3:8/7-plane polygon partition,43/38output vertices. SparseGPU proof passed; polygon corners could spill beyond housing. Superseded by current fragment clip.
- Rejected buildSurface measurement: that disk is intentionally oversized and rendered through stencil; it is not the physical aperture. Do not reuse its projected radius.
- Rejected direct screen-space cap: ignores bodycam's after-world expansion. Diagnostic screenshots/logs retained under fitted-fragment; they are not accepted final evidence.
