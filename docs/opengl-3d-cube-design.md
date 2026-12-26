# OpenGL ES 3.0 3D Cube Design Decisions

## Goal
Replace the Jetpack Compose `Canvas` painter's-algorithm renderer in the Scrambler screen with a native **OpenGL ES 3.0** renderer featuring **27 individual beveled 3D cubies**, visible internal gaps, an opaque inner core, slightly raised rounded stickers, and satin/glossy Blinn-Phong lighting—while keeping the existing orbit gestures, accessibility actions, theme integration, and pure-Kotlin unit-testable math/geometry.

## Recorded Decisions

| Area | Decision | Rationale / Implications |
| :--- | :--- | :--- |
| **Host view & GL version** | `GLSurfaceView` + **OpenGL ES 3.0** (opaque card-matched background) | Simpler lifecycle than custom EGL/`TextureView`, hardware Z-buffer and MSAA config fallback, opaque clear color matched to the enclosing `OutlinedCard` surface color for both light and dark themes. |
| **Cubie & face style** | **Rounded inset / slightly raised stickers** on beveled dark plastic cubies | Preserves the app's existing sticker aesthetic while giving physical relief and crisp specular rim highlights around each sticker edge. |
| **Internal gaps & core** | **Subtle realistic gaps** + **solid dark inner core** | Emphasizes the 27 individual cubies without looking skeletal; inner core prevents seeing background pixels straight through seams at any orbit angle. |
| **Materials & lighting** | **Satin plastic + slightly glossy stickers** (Blinn-Phong) | Soft ambient + upper-front-right directional key light + subtle fill/rim contribution; higher shininess/specular on stickers than on the dark plastic body/bevels. |
| **Orbit & starting pose** | **Keep current turntable orbit** starting at **`(0°, 0°)`** | Yaw around `+Y`, pitch clamped to `[-90°, 90°]`, inertial decay, double-tap and reset button spring back along shortest yaw, and existing 90° accessibility step actions. |

## Architecture & Geometry Plan

1. **Pure Kotlin Geometry & Math (`Cube3DGeometry.kt` + `Cube3DProjection.kt`)**
   - Keep `OrbitRotation`, `normalizeYawDegrees`, `clampPitchDegrees`, `isCube3DRotated`, and `calculateCube3DFocalLength` in `Cube3DProjection.kt` so existing unit tests remain valid and camera framing guarantees the cube's circumscribed sphere stays inside the viewport with zero clipping.
   - Add `Cube3DGeometry.kt` to procedurally generate pure Kotlin indexed triangle meshes (positions, normals, material flag, sticker index) so mesh validity, bounding radius, triangle winding, and cubie counts can be unit-tested on the JVM without an Android/GL context:
     - **27 beveled cubies** arranged on a `3 × 3 × 3` grid inside `[-1, 1]^3`, separated by a subtle gap (`GAP = 0.04f` in cube space, so cubie pitch `~0.68f` and cubie size `~0.64f` with chamfered edges and corners).
     - **Beveled cubie mesh:** Chamfered unit cube with flat faces, angled bevel strips along all 12 edges, and chamfered corner triangles on all 8 corners, each with smooth/angled outward normals so specular highlights catch the bevels.
     - **Solid dark inner core:** Scaled cube/box nestled inside the outer cubie ring so no ray passes through the center seams at any angle.
     - **54 slightly raised rounded stickers:** Attached only to the exterior faces of the 26 outer cubies, using the exact same `FaceBasis` (`u`, `v`, `normal`) ordering as `Transform.kt` / `Cube3DProjection.kt`. Each sticker is a rounded-corner extruded pad (top cap + beveled perimeter skirt) raised slightly off the cubie face so edges catch light without z-fighting.
   - **Vertex color / uniform lookup for stickers:** Pass each vertex's sticker slot (`0..53`, or `-1` for plastic/core) as a float attribute, and update a `vec3 uStickerColors[54]` uniform array whenever `CubeState` changes. This avoids rebuilding VBOs when generating a new scramble.

2. **OpenGL ES 3.0 Renderer (`Cube3DGLRenderer.kt`)**
   - `#version 300 es` shaders:
     - Vertex shader transforms positions and normals by `uMvp` and `uModelView`, passing view-space normal, view-space position, material id (`0` = plastic/core, `1` = sticker), and sticker index.
     - Fragment shader runs Blinn-Phong lighting with upper-front-right directional key light (matching existing `LIGHT_DIRECTION`), soft cool/neutral fill light, subtle hemisphere ambient so dark plastic shadows stay legible, and distinct shininess/specular strength for satin plastic vs. slightly glossy stickers.
     - Gamma-correct lighting (linearize input sRGB colors, encode final color back to sRGB) so sticker hues stay faithful to `CubeStickerColors`.
   - Background clear color synced from the enclosing Material 3 `OutlinedCard` container color (`colorScheme.surface` / card surface color) and dark/light plastic frame color from `CubeFrameColors`.
   - Depth testing (`GL_DEPTH_TEST`), back-face culling (`GL_CULL_FACE`), and `RENDERMODE_WHEN_DIRTY` (requesting frames only during drags, inertia/spring animations, scramble updates, theme changes, or viewport resizes) to minimize battery usage.
   - Custom `EGLConfigChooser` preferring 4× MSAA (with clean fallback to non-MSAA) and 24-bit depth buffer.

3. **Compose Integration (`Cube3DCanvas.kt`)**
   - Replace the inner `Canvas` inside `Cube3DCanvas` with `AndroidView(factory = ...)` hosting a `GLSurfaceView` configured for ES 3.0.
   - Preserve `Cube3DAngleState` (`rememberSaveable`), `calculateCube3DCanvasSize`, `CubeInteractiveHeaderLayout`, drag/inertia/double-tap pointer inputs, `ScramblerTestTags.CUBE_3D`, `cubeStickerCodes` semantics, and all `CustomAccessibilityAction`s.
   - Handle lifecycle cleanly with `LocalLifecycleOwner` (`onResume()` / `onPause()` on the `GLSurfaceView`).
   - Note: `ScramblerScreen`'s `OutlinedCard` hosts the `GLSurfaceView`; matching the clear color to `MaterialTheme.colorScheme.surface` keeps the square viewport visually seamless.

## Verification Checklist
- [x] Unit tests for `Cube3DGeometry` (27 cubies, 54 stickers mapped to every `Face`/`index`, normalized outward normals, valid indices, bounded within circumscribed radius `sqrt(3)`).
- [x] Existing `Cube3DProjectionTest` passes unchanged.
- [x] `./gradlew check` (including Spotless formatting, unit tests, and Android Lint with `warningsAsErrors = true`) passes.
- [x] Debug-signed release APK (`assembleRelease` with `scripts/sign_release_with_debug.gradle`) builds cleanly (`2.6 MB`) and passes `zipalign -c -P 16 4` 16 KB alignment verification.

## Follow-up Refinements

| Area | Decision | Details |
| :--- | :--- | :--- |
| **Cubie spacing** | Tighter gap & bevel + spherical core | `CUBE_3D_CUBIE_GAP = 0.016f`, `CUBE_3D_BEVEL_SIZE = 0.10 * CUBE_3D_CUBIE_HALF`, spherical inner core `CUBE_3D_CORE_RADIUS = 0.92f` (replaces cubic core whose `1.52f` corners poked through rotating outer slices). |
| **Default pose** | Slight tilt to peek at top | `CUBE_3D_DEFAULT_YAW_DEGREES = -14f`, `CUBE_3D_DEFAULT_PITCH_DEGREES = 24f` (reveals `UP` peek and subtle `RIGHT` sliver). |
| **Pinch-to-zoom** | `0.15x`–`10.0x` direct gesture | Unified `awaitEachGesture` handles single-finger orbit drag + inertia and two-finger pinch-to-zoom without stealing double-taps; zoom persists with orientation in `rememberSaveable` and resets when leaving 3D mode. |
| **Double-tap & reset** | Keep double-tap for reset | Both double-tap and the reset button smoothly spring orientation back to `(-14°, 24°)` and zoom back to `1.0x`. |
| **Camera FOV polish** | Blended pull-in + focal length | As zoom climbs from `1.0x` to `10.0x`, camera distance pulls in linearly from `5.0f` to `3.2f` (`NEAR_PLANE = 0.5f`) while scaling focal length to preserve exact magnification at `z = 0`. |
| **Settings Cube Size** | Ignored in 3D mode; UI unchanged | `Cube3DCanvas` ignores `scramblerCubeScale` and fills the available square card bounds; Settings slider stays visible and reverts back to `MAX_SCALE = 200%` for 2D net and single-face modes. |
| **Cube Style** | `Stickered` / `Stickerless` / `Ghost` | `ScramblerCubeStyle` persisted in DataStore (`STICKERED` default), always visible in Settings under Scrambler, 3D-only, instant switch via cached VAOs. **Stickerless** uses satin molded ABS with smooth linear-RGB blended edge/corner chamfers and dark inner seam walls. **Ghost** uses frosted translucent acrylic (`~42%` stickers, `~16%` outer frame, no internal walls/core, cool-slate tint on light-theme white stickers) with two-pass alpha blending (`GL_FRONT` then `GL_BACK`). |
| **Animated Playback** | Slice turns + Play/Pause + move pill | Minimal Play/Pause button beside Reset in `CubeInteractiveHeaderLayout`. Plays from solved (`300ms` hold) through all outer-face moves (`400ms` quarter, `600ms` double, `FastOutSlowInEasing`), ends on final scramble. Pause freezes mid-turn; Reset/double-tap resets camera only; live orbit & pinch remain active. Works across all 3 cube styles via a per-vertex `cubieGrid` attribute and `uSliceRotationMatrix`/`uSliceMaskAxis` shader uniforms with zero VBO rebuilds. Highlights the active move in `ScrambleMoveGrid` with a `primaryContainer` / `onPrimaryContainer` pill. |
| **Playback Controls Bar** | Replaces Generate button during playback | When playback is `PLAYING`, `PAUSED`, or `ENDED` (Portrait and Landscape), replaces `Generate New Scramble` with a 5-control bar: **Speed toggle** (`0.01×` → `0.1×` → `0.25×` → `0.5×` → `1×` → `2×`, elapsed cursor kept in nominal `1×` ms so mid-turn toggles never jump), **Step back** (smoothly rewinds the current or previous outer-face move at the selected playback speed; reverses smoothly mid-turn when toggling against Step forward; snaps and queues previous move on rapid taps), **Play / Pause / Replay** hero button (pauses active continuous or step animation; shows **Replay** icon in both the controls bar and header when `ENDED` at the final scramble and restarts from solved on tap), **Step forward** (smoothly animates the current or next outer-face move at the selected playback speed), and **Stop / Cancel** (returns immediately to final scramble and restores `Generate New Scramble`). Finishing playback stays in `ENDED` until Stop is tapped so users can immediately step back through the final moves or replay. |
| **Procedural Seam AO** | Per-vertex `ao` attribute (`stride = 14`) | Deterministic seam ambient occlusion computed in `Cube3DGeometry.kt` with zero extra textures or render passes. Exterior flat faces fan from a bright center (`ao = 1.0`) to subtle seam-lip darkening (`0.84–0.93`), matching adjacent bevel strips and corner triangles continuously; internal seam walls darken smoothly from `0.62` at the opening down to `0.22` near the core; raised vinyl sticker skirts dip subtly to `0.86` at the base. The fragment shader attenuates ambient/fill/rim by full `ao` and direct key diffuse/specular by `mix(0.45, 1.0, ao)`, while leaving **Ghost** mode and the matte inner core unoccluded (`ao = 1.0`). |

