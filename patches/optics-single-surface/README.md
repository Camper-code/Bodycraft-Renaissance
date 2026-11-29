# Single-surface optics — experiment, not a published release

## Current mode3: geometric zoom + complementary fragment clipping

One ordinary world submission and one output/depth surface. No full-scene second layer, magnified scene texture, new zoom framebuffer, pixel upscale or supersampling. Minecraft and its existing bodycam/ocular/thermal effects remain multipass; this does not claim that the whole game renders in one draw.

`LensClipShader` injects a GS and wraps the existing FS. Far triangles emit once. Near the aperture, retain the normal triangle and clip its magnified version against a four-plane guard box in homogeneous clip space. Maximum10output vertices per input triangle (3normal + up to7zoom). Original varyings are interpolated at clip intersections; flat varyings preserve the provoking value. The GS piece flag drives complementary `discard` predicates: zoom survives only inside the fitted aperture; normal geometry survives only outside. Thus no clear-colour holes or duplicated visible regions. Some extra local raster/fragment work remains; this is not free GPU work.

The FS intersects a model-relative ellipse (generic radius factor **0.95**, with measured per-model overrides: standard0.88, ACOG0.95, REAP0.94) with the existing ScopeLensContour nearest-exterior map (one-cell inset). Each scope uses its own captured physical ocular bounds, never a hardcoded screen centre/radius. `optics-apertures.properties` allows resource-pack overrides per attachment ID; unknown IDs use the default factor. No extra vignette is added: the native ocular shading/settings are retained. An explicit QA-only uniform bypasses native shading for measurement; its default is0.

Lens measurements arrive after world rendering. Bounded one-frame velocity prediction follows the moving aperture; captured contour coordinates are translated with the predicted aperture, not sampled at fixed screen coordinates. Switching attachments or stale/resized data invalidates the previous aperture. This is **not current-frame exact model evaluation**; abrupt motion retains a one-frame information limit.

### Critical: bodycam coordinates

Bodycam's after-world post-process radially expands the scene BEFORE the physical weapon/ocular is drawn. Ocular AABB/contour coordinates are therefore NOT raw world-buffer coordinates. Clipping directly with them still spills outside the model after bodycam expansion.

Before world rendering, map the captured/predicted ocular centre and cardinal radius points into bodycam source coordinates with `LensGeometry.sample`, frame shift and shutter shear. The two full basis columns retain cross-axis terms for the coarse geometry guard. The fragment stage performs a radial inverse plus shutter refinements to recover physical lens coordinates; the actual GPU-vs-independent-CPU proof covers an off-centre warped aperture. This supersedes the earlier local-affine-only clip.

UBO160bytes: optics, source radii, frame, contour rect, contour grid, captured physical bounds, inverse basis, bodycam warp, shift/shear flags and predicted centre. Hardware texture15 carries the contour. Bind with raw GL and restore active unit (Minecraft's cache has12slots). No new render target/pass or pixel upscale. Existing vanilla/Veil relink hooks retained.

## Verification / scope

Actual AppleM4 GPU sparse-wall proof (`LocalClipProof`): candidate1draw / ordinary2D target /2input triangles. Analytic cap260544checked pixels; irregular notched physical contour262144; compressed source/physical-coordinate mask262144. Each independently compared with normal/10x reference images, zero mismatches/holes. Reference renders are test-only, not the candidate pipeline.

Minecraft isolated runtime: baselines plus2.5xACOG,10xstandard and4xthermal, and three moving10x captures. Historical6zoomed views were initially assessed as contained, but the owner rejected their centre/radius alignment. The instrumented41739 revision below supersedes that visual assessment. Runtime checks117successful shader link events, one GS on checked solid shader, non-layered main attachment, one AFTER_LEVEL event/frame. Evidence: workspace research/bodycraft-renaissance-20261129/single-surface/fitted-fragment/REPORT.md.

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

## Owner41739/41743 — measurement correction (supersedes41729 fit claims)

The prior10/10 GPU/architecture checks did **not** establish physical lens alignment; owner rejected the screenshot. QA now colours surviving zoom fragments magenta, ordinary fragments cyan, draws the actual stencil contour green, measured contour centre cyan and calibrated projection centre red, with an independent inset reference circle yellow. GPU readback is confined to the separate QA addon, never the shipped implementation.

Fitting the observed contour/actual fragment colour hull found a36.9px centre shift and73px radius difference at2560x1600 on10x standard (moving34.5px/80px). The physical contour centre is not necessarily the full model ocular AABB centre. The oversized screen disk's model pivot is also NOT the optical centre (its standard-scope Y was wrong by>200px); diagnostic captureSurface values must never become projection defaults.

Per-model centre biases and radius factors now live in optics-apertures.properties. Standard8x uses+0.064ofAABBverticalradius (not screen-centred), ACOG+0.0025; other fields from measured stencil fit. Three models calibrated, not a claim every built-in/special gun attachment was measured. Unlisted IDs retain explicit generic fallback. Profiles scale/move with the model's measured frame bounds.

Fragment clipping now inverts the radial bodycam map and shutter shear, rather than relying solely on an affine approximation. Five Newton steps per radial solve, two shutter refinements, only within the coarse aperture guard. No new world pass/target/supersampling. UBO160bytes. Existing ocular shading remains the native formula with no added dark ring; a QA-only diagnostic uniform can bypass tint/vignette/thermal palette for colour measurements, default0. Prior byte-identical native shader claim applies only to41729, not this diagnostic revision (native branch is retained).

HIP weapon-local pivot unrestricted range3→4degrees, soft tail1→1⅓degrees (+33%). Same total quaternion orientation, more allocation at the receiver/muzzle midpoint, less torso allocation. ADS and reload behaviour unchanged. Actual live helper regression covers1/3/4/6/10/20degrees and composition invariance.

Independent nonlinear GPU proof compares against CPU forward-map bisection (different inverse algorithm), with radial warp, nonzero lens offset and shutter shear;261485pixels/0mismatches. Prior4 GPU proofs still pass. Final measured runtime outcome is in workspace diagnostic-aperture/REPORT.md, not inferred from this README.
