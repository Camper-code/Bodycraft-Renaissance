# Single-surface optics — experimental Minecraft implementation / local clipping

Owner41693 explicitly asks to proceed assuming sufficient triangles. This implements that experiment, not a claim that arbitrary Minecraft meshes meet the assumption. Kept separate from shipped optics151.

## Pipeline

- Replace only world vertex shaders: retain original vertex work/varyings, then select a narrower clip-space projection around the ocular centre for vertices landing inside the lens.
- Same input mesh/vertex count. No geometry shader, geometry duplication, array texture, second render target, magnified scene texture, second world submission, extra zoom post-process or supersampling.
- Uses the ordinary render target/depth. Existing ocular tint/stencil/reticle/thermal effects remain, with original 1:1 scene sampling. Those pre-existing effects still have their own operations; “single pass” here refers to the added zoom/world projection, not eliminating Minecraft's full multipass pipeline.
- `mode=0`: literal conditional matrix selection. `mode=1`: optional source annulus collapse to lens rim with unchanged mesh. This may reduce overlapping normal/magnified geometry; it does not repair undersampling of vertices.
- UBO enabled only during the world submission, disabled before viewmodel/UI. The viewmodel does not zoom or deform. Compatible with both original linking and Veil relinking, via the stable integration hooks.
- Failed shader compilation/link disables experimental projection; original shaders are restored on link failure.

## Known limitations / not a finished replacement

The sparse wall counterexample remains valid. Vertices cannot infer a lens intersection occurring entirely inside a triangle. A dense-mesh assumption is an experiment, not a solution for missing topology. Strict selection can overlap/fold polygons at the boundary. Rim mode collapses a source annulus; finite triangles still span it.

Ocular screen bounds become available after world rendering. Prototype uses preceding frame bounds, including radius/centre; moving ADS has one-frame boundary latency. Lighting reconstruction continues to use the original inverse projection; this experiment does not claim correct non-linear light reconstruction. Existing frustum culling is unchanged. Do not claim universal thermal/depth correctness or M1 performance from local M4 tests.

## Build

Use `build.py` with the same dependency arguments as `../optics151/build.py`, but pass an empty output directory. Requires unmodified 1.5.0 body and original TaCZ base. Produces **1.5.2-vertex-experiment**, not a normal release/update feed. Test addon is separate and never included in the two runtime jars.

`conditional.vsh` / `SingleSurfaceProof.java` / `probe.py` preserve the original independent GPU counterexample. Minecraft implementation is `GeometryOptics.java`; bounds hook is `PatchBounds.java`. Runtime QA evidence is kept under workspace `research/bodycraft-renaissance-20261129/single-surface/minecraft`.

## Owner41699: housing guard band and local clipping

`-Drenaissance.optics.vertexMode=2`: expanded-domain vertex-only transition. The true optical core uses the magnified projection, a source annulus is compressed into the opaque housing band, and outer scene vertices stay fixed. No GS or extra topology. Still limited by existing tessellation.

`-Drenaissance.optics.vertexMode=3`: optional local polygon partition in `LensClipShader.java`. Uses a geometry stage, **one output surface**, the original world submission and ordinary depth target. Far-out triangles pass through unchanged; wholly magnified-core triangles emit once with the scope projection. Boundary triangles are split/interpolated in homogeneous clip space. Ordinary pieces are clipped OUTSIDE an eight-plane convex lens boundary; magnified pieces are clipped INSIDE that same boundary. No overlapping background/zoom image regions and no whole-scene two-layer emission as in151. The source annulus obscured by the scope is omitted. New vertices are generated only for clipped boundary pieces. A conservative 43-output-vertex budget is checked against the actual driver's component limit before linking.

The octagon circumscribes the visible ocular ellipse with plane support1.02x the captured lens radii (corners reach about1.104x). This deliberately places the projection seam beneath the opaque scope housing. It is NOT an exact circular boundary; a sufficiently wide opaque bezel is required. Thin/irregular housings may reveal seam corners; geometry is not automatically measured against every housing silhouette.

Hardware clipping alone does not run the VS again for newly generated boundary vertices and cannot assign two different projections to the two resulting pieces. The geometry stage explicitly constructs those pieces before rasterization. Existing texture/fog/colour varyings are interpolated at the intersections; flat varyings retain the source triangle's provoking-vertex value.

Independent actual GPU proof: `LocalClipProof.java` renders a deliberately sparse2-triangle checkerboard wall, with10x optics. One candidate draw, one ordinary2D target,8clipplanes;250428interior/non-border pixels match the appropriate direct normal/10x reference,0mismatches and0uncovered pixels on AppleM4. Reference draws are isolated validation, not additional candidate-frame passes. This validates the sparse-wall clipping construction, not complete Minecraft visual acceptance or performance.

Actual driver output budgeting: use (5*planes+3) emitted vertices conservatively. On M4, cruor stain uses7planes/38vertices to fit25components within1024; other tested programs use8planes/43vertices. Housing must hide the slightly different polygon boundary of those materials.
