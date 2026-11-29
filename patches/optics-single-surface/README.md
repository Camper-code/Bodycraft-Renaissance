# Single-surface optics — experiment, not a published release

## Current mode3: geometric zoom + complementary fragment clipping

One ordinary world submission and one output/depth surface. No full-scene second layer, magnified scene texture, new zoom framebuffer, pixel upscale or supersampling. Minecraft and its existing bodycam/ocular/thermal effects remain multipass; this does not claim that the whole game renders in one draw.

`LensClipShader` injects a GS and wraps the existing FS. Far triangles emit once. Near the aperture, retain the normal triangle and clip its magnified version against a four-plane guard box in homogeneous clip space. Maximum10output vertices per input triangle (3normal + up to7zoom). Original varyings are interpolated at clip intersections; flat varyings preserve the provoking value. The GS piece flag drives complementary `discard` predicates: zoom survives only inside the fitted aperture; normal geometry survives only outside. Thus no clear-colour holes or duplicated visible regions. Some extra local raster/fragment work remains; this is not free GPU work.

The FS intersects a model-relative ellipse (default radius factor **0.78**, down from0.82:4.88% smaller) with the existing ScopeLensContour nearest-exterior map (one-cell inset). Each scope uses its own captured physical ocular bounds, never a hardcoded screen centre/radius. `optics-apertures.properties` allows resource-pack overrides per attachment ID; unknown IDs use the default factor. No extra vignette is added: the original ocular fragment shader and its native shading/settings are preserved byte-for-byte.

Lens measurements arrive after world rendering. Bounded one-frame velocity prediction follows the moving aperture; captured contour coordinates are translated with the predicted aperture, not sampled at fixed screen coordinates. Switching attachments or stale/resized data invalidates the previous aperture. This is **not current-frame exact model evaluation**; abrupt motion retains a one-frame information limit.

### Critical: bodycam coordinates

Bodycam's after-world post-process radially expands the scene BEFORE the physical weapon/ocular is drawn. Ocular AABB/contour coordinates are therefore NOT raw world-buffer coordinates. Clipping directly with them still spills outside the model after bodycam expansion.

Before world rendering, map the captured/predicted ocular centre and cardinal radius points into bodycam source coordinates with `LensGeometry.sample`, frame shift and shutter shear. The two full basis columns retain cross-axis terms; the FS inverse basis maps source pixels back to physical lens-relative coordinates. This fixes the previous diagonal-only fit's asymmetric skew, but remains a local affine approximation of radial distortion, not a mathematically exact nonlinear inverse.

UBO112bytes: optics, source radii, frame, contour rect, contour grid, captured physical bounds, inverse basis. Hardware texture15 carries the contour. Bind with raw GL and restore active unit (Minecraft's cache has12slots). No new render target/pass or pixel upscale. Existing vanilla/Veil relink hooks retained.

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

## Owner41729 revision

GPU proof adds a deliberately off-centre (0.19,-0.11), sheared aperture at0.78, checked against independent normal/10x images. Earlier circle/irregular/compressed-source tests remain. Runtime uses three scope models, attachment swaps and sinusoidal yaw/pitch with direction reversals. See workspace `research/bodycraft-renaissance-20261129/single-surface/tracked-aperture/REPORT.md` for actual results and remaining limits. No public release or owner installation is implied.
