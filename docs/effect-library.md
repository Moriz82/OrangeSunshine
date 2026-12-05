# Orange Sunshine effect library (1.21.11, R2)

This document is the **authority for effect IDs and effect modules** (ruling R19). Plan 3 (realism engine) writes per-effect intensities against these IDs. Plan 4 (`docs/superpowers/plans/2026-12-03-plan-4-render-1.21.11.md`) implements the modules on the R2 backend. A later backend (R1, R3) implements the same modules and keeps the same IDs.

Spec: `docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md`, sections 11A and 11.
Look reference: the PsychonautWiki effect pages and replications, summarised in `.superpowers/research/psychonautwiki-substances.md` ("Visual effect reference" and "Recurring non-visual effects"). The wiki's images and GIFs are used only as visual reference. They are not shipped in the mod.

## 1. Rules

- **ID format.** `orangesunshine:<visual|auditory|physical|cognitive>/<snake_case of the PsychonautWiki effect name>`. Lower case, ASCII (`déjà vu` becomes `deja_vu`), every run of non-alphanumeric characters becomes one `_`. The wiki's "Multisensory", "Transpersonal" and "Disconnective" groups map to `cognitive`, except `visual_disconnection`, which is `visual`.
- **One module, one input.** Each effect is one module with a single intensity input from 0 to 1 (spec 11A). A module may read the frame's shared values (time, partial tick, tint colour, geometry style, seed), never another effect's intensity.
- **Combining.** Several substances can drive one effect. `EffectSink.add` combines contributions as `1 - (1 - a)(1 - b)`, so the result stays within 0 to 1 and never decreases.
- **Status values.**
  - `keep`: the existing Orange Sunshine or Psychedelicraft implementation stays, moved behind the effect key (and into an uber pass where it is a shader).
  - `rewrite`: an existing effect is reimplemented (new technique, new pass, or a shader restored from 1.16.5).
  - `new`: no implementation exists today.
  - `omitted`: no module. The Technique cell then says either `Alias of <id>` (the closest gameplay equivalent: the intensity is added to that effect) or `None: <reason>`.
- **Levels.** Where the wiki defines levels, intensity maps to level `L = ceil(i * N)` for `i > 0` (equal bands), with `N` the number of wiki levels. Inside a band the module scales smoothly, so there is no visible step at a band edge.
- **Photosensitivity.** With `visual.photosensitivitySafe = true` (default), no term may change scene luminance faster than 3 Hz. All shader time frequencies are multiples of 1/64 Hz (needed for wrap continuity, see section 3).
- **Sober cost.** Every hook checks `EffectFrame.isSober()` (one field read) before any other work. No pass runs and no uniform upload happens while all intensities are 0 (spec 11.2).
- **Parity test.** `EffectsMatchLibraryDocTest` parses this file. Every table row whose first cell is a backticked `orangesunshine:` ID is read. Rows with status `keep`, `rewrite` or `new` must equal the registered `Effects` keys. Rows with `Alias of` must equal `Effects` aliases. Every ID in the section 12 index must be registered as omitted. Change this file and `Effects` in the same commit.

### Column legend

- **Pass:** `F1` warp pass, `F2` composite pass, `F3` temporal pass, `L` quarter-resolution chain (L1 to L4), `ENT` entity render state, `CAM` camera, FOV or hand transform on the CPU, `SND` sound engine, `HUD` GUI, chat or item property, `SRV` server tick (attributes, food, air). Section 2 describes the passes.
- **Uniforms:** `W.` is the `OsWarp` block, `C.` is `OsComposite`, `T.` is `OsTemporal`, `L.` is `OsLowRes` (section 3).
- **Cost class:** `C0` CPU or entity only, no screen pass. `C1` arithmetic inside an existing pass. `C2` up to 8 extra texture taps inside an existing pass. `C3` needs the quarter-resolution chain or a persistent low-res buffer. `C4` needs the full-resolution temporal pass and its history copy.
- `i` is the effect intensity. `t` is `EffectFrame.timeSeconds()`.

## 2. Pass-merge layout (R2)

The R2 backend does not use `PostChain` or `post_effect` JSON. On 1.21.11, `PostChain.addToFrame` allocates a `HashMap` per call, the deprecated `PostChain.process` allocates a `FrameGraphBuilder` per call, and `PostPass.addToFrame` allocates a stream list and lambdas. The vanilla `CrossFrameResourcePool` allocates on every acquire and release. All of these break the no-allocation rule. The backend therefore builds `RenderPipeline`s from `RenderPipelines.POST_PROCESSING_SNIPPET` with the vanilla `minecraft:core/screenquad` vertex shader, exactly as `PostPass` does, and drives them through `CommandEncoder.createRenderPass` with its own persistent targets. This is a recorded deviation from the spec's "vanilla pool" and `post_effect` wording, made to satisfy the stricter performance rules.

| Order | Pass | Reads | Writes | Runs when |
|---|---|---|---|---|
| 0 | depth snapshot (`RenderTarget.copyDepthFrom`) | main depth | `DepthSnap` | a depth-using term is active. Taken in `GameRenderer.renderLevel` just before the depth clear that precedes the hand. |
| 1 | **F1 `os_warp`** (UV displacement) | main or copy, `DepthSnap`, noise and flow textures | `W` | any `F1` effect is active |
| 2 | L1 `os_downsample` (bright pass) | `W` or main | `QA` (1/4 x 1/4) | any `L` effect is active |
| 3 | L2, L3 `os_blur` (separable, 9 taps) | `QA`, `QB` | `QB`, `QA` | as L1 |
| 4 | L4 `os_after` (accumulate, decay) | `QA`, `AfterPrev` | `AfterNext` (ping-pong) | `visual/after_images` |
| 5 | **F2 `os_composite`** (colour, overlay, sharpen, blur mix, radial blur, recursion) | `W` or main, `QA`, `After`, `DepthSnap`, bits texture | `C` or main | any `F2` effect is active |
| 6 | **F3 `os_temporal`** (tracers, frame hold) | `C`, `History` | main | any `F3` effect is active |
| 7 | history copy (`copyTextureToTexture`) | main | `History` | F3 ran and the hold schedule allows a refresh |

- The first active full-resolution pass reads the main target. If only one full-resolution pass is active, the main target is first copied to a scratch target with `copyTextureToTexture`. The last active pass writes the main target.
- With every effect active: 3 full-resolution passes plus 4 passes at 1/16 of the pixels, about 3.25 full-screen equivalents. This meets the spec target of at most 4.
- `REDUCED` quality uses one pass, `os_composite_reduced`: colour terms, cheap warp terms (drifting, double vision, vibration, slicing) and the vignette. It uses no depth, no quarter-resolution chain and no history. `OFF` runs no screen pass. Only `CAM`, `ENT`, `SND`, `HUD` and `SRV` modules stay active.
- Recursion and radial blur are listed as multi-pass in spec 11.2. Here they are single-pass formulations inside F2: recursion is an analytic Droste mapping (one tap), radial blur is 8 taps. Bloom, blur and depth of field stay multi-pass in the L chain, as the spec requires.
- Targets: `W`, `C` and `History` at full resolution (`RGBA8`). `QA`, `QB`, `AfterA` and `AfterB` at quarter resolution. `DepthSnap` with depth. They are created at the first non-sober frame, resized when the main target size changes, and destroyed after 200 sober ticks. `TextureFormat` on 1.21.11 has only `RGBA8`, `RED8`, `RED8I` and `DEPTH32`, so `History` and `After` use ordered dither and a forced minimum decay to prevent RGBA8 feedback from sticking.

## 3. Uniform blocks (std140)

All fields are `float` unless marked. Offsets are in floats. `UberLayout` (Java) holds the same offsets as constants, and `ShaderLayoutConsistencyTest` checks the GLSL blocks against it.

- **`OsWarp`** (32 floats, 128 bytes): 0 `Time`, 1 `InvWidth`, 2 `InvHeight`, 3 `UseDepth`, 4 `DriftAmp`, 5 `DriftLevel`, 6 `WaveSmall`, 7 `WaveBig`, 8 `WaveWiggle`, 9 `DistantDeform`, 10 `FlowAmount`, 11 `HeatAmount`, 12 `DoubleAlpha`, 13 `DoubleDist`, 14 `DoubleStretch`, 15 `Vibrate`, 16 `SymAmount`, 17 `SymFolds`, 18 `CubismAmount`, 19 `OrbismAmount`, 20 `CellSize`, 21 `SliceAmount`, 22 `SliceAngle`, 23 `SliceCount`, 24 `SlicePhase`, 25 `DepthWarp`, 26 `LensWarp`, 27 `Zoom`, 28 `Seed`, 29-31 padding.
- **`OsComposite`** (44 floats, 176 bytes): 0 `Time`, 1 `InvWidth`, 2 `InvHeight`, 3 `UseDepth`, 4 `ShiftAmount`, 5 `ShiftSpeed`, 6 `ShiftSpatial`, 7 `Enhance`, 8 `Darken`, 9 `Exposure`, 10 `ReplaceAmount`, 11 `ReplaceFrom`, 12 `ReplaceTo`, 13 `Inversion`, 14 `TintAmount`, 15 `Haze`, 16-19 `TintColor` (`vec4`, offset 64 bytes), 20 `GeoLevel`, 21 `GeoAlpha`, 22 `GeoStyle`, 23 `GeoSpeed`, 24 `Patterning`, 25 `RecursionAmount`, 26 `RecursionScale`, 27 `RecursionSpeed`, 28 `Glare`, 29 `Diffraction`, 30 `AfterStrength`, 31 `AcuityBlur`, 32 `FocusDepth`, 33 `Sharpen`, 34 `Bumpy`, 35 `DigitalAmount`, 36 `DigitalLevel`, 37 `InternalAlpha`, 38 `InternalLevel`, 39 `Vignette`, 40 `RadialBlur`, 41 `Seed`, 42 `WhiteOut`, 43 padding.
- **`OsTemporal`** (4 floats, 16 bytes): 0 `TracerWeight`, 1 `TracerHue`, 2 `HoldMix`, 3 `DitherSeed`.
- **`OsLowRes`** (8 floats, 32 bytes): 0 `InvWidth`, 1 `InvHeight`, 2 `BlurDirX`, 3 `BlurDirY`, 4 `Threshold`, 5 `AfterDecay`, 6 `AfterInject`, 7 padding.
- **Samplers:** `InSampler`, `DepthSampler`, `NoiseSampler`, `FlowSampler`, `BlurSampler`, `AfterSampler`, `BitsSampler`, `HistorySampler`.
- **Time.** `Time = ((shaderTicks % 81920) + partialTick) / 20`, so it wraps every 4096 s. `shaderTicks` is a client-owned count of normal client level ticks. It is not the level's game time, because server time packets can set that value back (Plan 4 ruling P4-R3). A frequency that is a multiple of 1/64 Hz completes a whole number of cycles in 4096 s, so the wrap is invisible. The tick count stops when the game is paused or `/tick freeze` is active, which freezes the effects and makes screenshots deterministic.

## 4. Visual effects

| ID | Wiki look | Technique | Pass | Uniforms | Intensity mapping | Cost | Status |
|---|---|---|---|---|---|---|---|
| `orangesunshine:visual/after_images` | A bright object leaves a lingering, often complementary-coloured ghost after the gaze moves. | Bright pass of the L chain is max-blended into a persistent quarter-res buffer that decays. F2 subtracts it as a complementary ghost. | L, F2 | `L.Threshold`, `L.AfterDecay`, `L.AfterInject`, `C.AfterStrength` | AfterStrength 0.6i. Half-life 0.25 s + 1.75 s * i. Threshold 0.85 - 0.25i. | C3 | new |
| `orangesunshine:visual/autonomous_entities` | Perceived beings that act and talk on their own. Wiki levels 1-5 rise from no speech to coherent speech. | Hallucination entities (`EntityHallucination`, `RastaHeadHallucination` with `ChatBot`) drawn through extracted entity render state. | ENT | entity tint | L = ceil(5i): 1 silent, 2 gibberish, 3 fragments, 4 short ChatBot lines, 5 full ChatBot talk. Spawn chance 0.002i per tick. | C0 | rewrite |
| `orangesunshine:visual/brightness_alteration` | The environment looks darker (or brighter) than it is. | Exposure multiply in the colour stage, darker direction. Brighter vision comes from `physical/pupil_dilation`. | F2 | `C.Darken` | Darken 0.45i (colour * (1 - Darken)). | C1 | new |
| `orangesunshine:visual/colour_enhancement` | Colours look brighter, more saturated and more distinct. | Saturation and contrast matrix: Psychedelicraft simple-effects saturation plus the restored 1.16.5 `color_convolve`. | F2 | `C.Enhance` | Enhance += 0.8i (saturation * (1 + Enhance), contrast * (1 + 0.3 Enhance)). | C1 | keep |
| `orangesunshine:visual/colour_replacement` | One colour range is swapped for another. | Hue-band remap: hues within 30 degrees of ReplaceFrom rotate to ReplaceTo. Full negative appears only at the top of the range (absorbs legacy inversion). | F2 | `C.ReplaceAmount`, `C.ReplaceFrom`, `C.ReplaceTo`, `C.Inversion` | ReplaceAmount i. Hues from `EffectFrame.seed()`. Inversion smoothstep(0.85, 1, i). | C1 | new |
| `orangesunshine:visual/colour_shifting` | Colours cycle through the spectrum over time and across the scene. | Hue rotation by time, screen position and linear depth: restored 1.16.5 HUE_AMPLITUDE (`depth.fsh`) plus Psychedelicraft colour hallucination. | F2 | `C.ShiftAmount`, `C.ShiftSpeed`, `C.ShiftSpatial`, `C.UseDepth` | ShiftAmount i (one hue turn at 1). ShiftSpeed (1 + round(7i)) / 64 Hz. ShiftSpatial 0.5i. | C1 | rewrite |
| `orangesunshine:visual/colour_suppression` | Colours look washed out or grey. (Not in the research list. It holds the legacy desaturation modifier. Plan 3 confirms the wiki page name.) | Negative saturation in the same matrix as enhancement. | F2 | `C.Enhance` | Enhance -= 0.9i. | C1 | keep |
| `orangesunshine:visual/colour_tinting` | The whole scene takes on one colour cast. | Luminance-preserving mix toward `EffectFrame.tintRgb()` (substance colour). Replaces the GUI fills in `DrugVisualOverlay`, `PowerOverlayScreenEffect` and `WarmthOverlayScreenEffect`. | F2 | `C.TintAmount`, `C.TintColor` | TintAmount 0.35i. | C1 | rewrite |
| `orangesunshine:visual/depth_perception_distortions` | Near and far objects seem at the wrong distance, and depth layers slide. | Depth-weighted parallax: UV offset scales with (linear depth - focus), so far layers move against near ones. | F1 | `W.DepthWarp`, `W.UseDepth` | DepthWarp 0.012i * sin(2 pi t / 16). | C1 | new |
| `orangesunshine:visual/diffraction` | Light sources and bright edges show rainbow fringes and halos. | Psychedelicraft coloured bloom on the L chain, sampled with a per-channel radial offset. Replaces the GUI fill `LensFlareScreenEffect`. | L, F2 | `L.Threshold`, `C.Diffraction` | Diffraction i. Channel offset 0.004i of screen width. | C3 | rewrite |
| `orangesunshine:visual/double_vision` | Two overlapping copies of the scene. Wiki levels 1-3 (subtle, distinct, intense). | Second tap at an offset, alpha-blended. Psychedelicraft `double_vision`, now a term of F1. | F1 | `W.DoubleAlpha`, `W.DoubleDist`, `W.DoubleStretch` | L = ceil(3i): DoubleDist 0.003 / 0.008 / 0.015. DoubleAlpha 0.5 min(1, 3i). Stretch period 32 s. | C2 | keep |
| `orangesunshine:visual/entity_contact` | Contact with autonomous beings. (The wiki page has no text.) | Alias of `orangesunshine:visual/autonomous_entities` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/environmental_cubism` | Surfaces seem to break into cubes and grid-aligned blocks. | UV quantised to cells with per-cell jitter and dark cell edges. | F1 | `W.CubismAmount`, `W.CellSize` | CubismAmount i. CellSize 48 px - 32i. | C1 | new |
| `orangesunshine:visual/environmental_orbism` | Surfaces bulge into spheres or curve around a point. | Per-cell spherical lens bulge (shares the cell grid with cubism). | F1 | `W.OrbismAmount`, `W.CellSize` | OrbismAmount 0.6i. | C1 | new |
| `orangesunshine:visual/environmental_patterning` | Fine geometric patterns appear on textures and surfaces. | Pattern from the geometry generator, depth-locked and masked by local luminance variance so it sits on textured surfaces. | F2 | `C.Patterning`, `C.GeoStyle` | Patterning 0.5i. | C1 | new |
| `orangesunshine:visual/external_hallucination` | Objects or beings appear in the open-eyed world. Wiki levels 1-4 (fleeting, vague, partial, fully defined). | Hallucination entities via render state. The level sets alpha, lifetime, placement and AI. | ENT | entity tint | L = ceil(4i): alpha 0.25 / 0.5 / 0.8 / 1.0, lifetime 1 / 3 / 10 / 30 s. L1-2 periphery only. L4 full AI. | C0 | rewrite |
| `orangesunshine:visual/frame_rate_enhancement` | Motion looks smoother than normal. | None: the game cannot show more frames than it renders, and no gameplay equivalent exists. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/frame_rate_suppression` | Vision stutters as if at a low frame rate. | F3 shows the held `History` frame and refreshes it only every N frames. | F3 | `T.HoldMix` | Perceived rate 20 fps - 14i. N = round(display fps / perceived rate). | C4 | new |
| `orangesunshine:visual/geometry` | Geometric forms overlay vision, from faint noise to forms that replace the world. Wiki levels 1-8B. | One procedural generator in F2 with four styles (lattice, fractal, organic, mechanical) set by `EffectSink.setGeometryStyle`. Level 5 and up is depth-locked. Levels 6-7 replace the scene. | F2 | `C.GeoLevel`, `C.GeoAlpha`, `C.GeoStyle`, `C.GeoSpeed`, `C.WhiteOut` | L = ceil(8i). GeoAlpha per level 0.05, 0.12, 0.2, 0.3, 0.4, 0.55, 0.75, 0.9. Levels 8A and 8B (semantic network, inner mechanics of consciousness) are shown as the closest: L7 plus RecursionAmount 0.5 and WhiteOut 0.3. | C2 | new |
| `orangesunshine:visual/internal_hallucination` | Scenes and beings appear with closed eyes. Wiki levels 1-5. | Active only while the eyes are closed: in bed, or while the new unbound "Close eyes" key is held. The screen darkens, then an internal scene from the geometry generator and recursion is drawn. Levels 4-5 show settings and landscapes. | F2 | `C.InternalAlpha`, `C.InternalLevel` | L = ceil(5i). InternalAlpha eyesClosed * (0.2 + 0.16 L). | C1 | new |
| `orangesunshine:visual/machinescapes` | Visions of large mechanical structures. | Alias of `orangesunshine:visual/geometry` (Plan 3 sets the mechanical style for substances that list it) | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/magnification` | Distant things look closer and larger, as through binoculars. | FOV narrowed through a return-value hook on `GameRenderer.getFov`, plus a light edge radial blur. | CAM, F2 | `C.RadialBlur` | FOV * (1 - 0.3i). RadialBlur 0.2i (8 taps). | C2 | new |
| `orangesunshine:visual/object_activation` | Static objects seem to breathe or come alive. | Idle living entities (armour stands included) get a slow breathing scale pulse, applied in `LivingEntityRenderer.scale` from a value stored on the render state. | ENT | none | Pulse amplitude 0.06i, period 4 s. | C0 | new |
| `orangesunshine:visual/object_alteration` | Objects look changed in size or shape. | Stable per-entity non-uniform stretch in `LivingEntityRenderer.scale`, chosen by hash(entity id, seed). | ENT | none | Stretch up to 25% * i. Share of entities affected 0.3 + 0.7i. | C0 | new |
| `orangesunshine:visual/pattern_recognition_enhancement` | Seeing faces and meaningful shapes in random textures. | Alias of `orangesunshine:visual/environmental_patterning` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/pattern_recognition_suppression` | Familiar objects and faces become hard to recognise. | Alias of `orangesunshine:cognitive/memory_suppression` (icons and slots obscured) | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/peripheral_information_misinterpretation` | Things at the edge of vision are mistaken for objects or beings. | Short-lived hallucination entities spawned only more than 50 degrees off the view axis. They despawn when the view turns toward them. | ENT | entity tint | Spawn chance 0.01i per tick. Lifetime up to 2 s. Alpha 0.6. | C0 | new |
| `orangesunshine:visual/perspective_distortions` | The scene seems stretched, tilted or wrongly scaled. | Slow FOV oscillation through the `getFov` hook, plus barrel and pincushion lens warp. | CAM, F1 | `W.LensWarp`, `W.Zoom` | FOV +/- 8 degrees * i, period 16 s. LensWarp 0.15i * sin(2 pi t / 16). | C1 | new |
| `orangesunshine:visual/perspective_hallucinations` | Seeing the scene from a viewpoint other than one's own. | Existing `DriftingCamera` out-of-body view through `MixinCamera` (`isDetached`). | CAM | none | Active above i = 0.3. Drift distance 0.5 + 3.5i blocks. | C0 | keep |
| `orangesunshine:visual/recursion` | The scene repeats inside itself without end. | Analytic Droste mapping in F2 (one log-polar tap). Replaces Psychedelicraft `kaleidoscope_recursion` and the 1.16.5 layered `recursion.fsh`. | F2 | `C.RecursionAmount`, `C.RecursionScale`, `C.RecursionSpeed` | RecursionAmount i. Scale 2. Speed (1 + round(3i)) / 32 Hz. | C2 | rewrite |
| `orangesunshine:visual/scenarios_and_plots` | Closed-eye visions that follow a story. | Alias of `orangesunshine:visual/internal_hallucination` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/scenery_slicing` | The scene is cut into slices that shift against each other. | UV offset per band along an angled axis. | F1 | `W.SliceAmount`, `W.SliceAngle`, `W.SliceCount`, `W.SlicePhase` | SliceCount 3 + round(9i). Offset 0.03i. Phase period 16 s. | C1 | new |
| `orangesunshine:visual/settings_sceneries_and_landscapes` | Whole places appear with closed eyes. | Alias of `orangesunshine:visual/internal_hallucination` (levels 4-5) | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/shadow_people` | Dark human-like figures at the edge of vision. | Black-tinted player-model hallucination entities in dim light or the periphery. They fade when looked at. | ENT | entity tint | Spawn where block light < 8 or more than 40 degrees off axis. Chance 0.004i per tick. Alpha 0.7i. | C0 | new |
| `orangesunshine:visual/symmetrical_texture_repetition` | Surfaces mirror and repeat in symmetric tiles. | Kaleidoscope fold of UV (Psychedelicraft and 1.16.5 kaleidoscope), now a term of F1. | F1 | `W.SymAmount`, `W.SymFolds` | SymAmount i. SymFolds 4 + round(4i). | C1 | rewrite |
| `orangesunshine:visual/tracers` | Moving objects leave trails. Wiki levels 1-4. | F3 blends the persistent history frame into the output, with dither against RGBA8 banding. Replaces the GUI fill `MotionBlurScreenEffect`. | F3 | `T.TracerWeight`, `T.TracerHue` | L = ceil(4i): TracerWeight 0.35 / 0.55 / 0.75 / 0.9. TracerHue 0.05 L. | C4 | rewrite |
| `orangesunshine:visual/transformations` | Objects and creatures turn into other things. | Existing identity swap (`EntityIdentitySwapHallucination` through `MixinEntityRenderDispatcher`), plus `hostile_villagers` and `friendly_zombies`. | ENT | none | Swap chance 0.001i per tick per visible mob. Duration 5-20 s. | C0 | keep |
| `orangesunshine:visual/unspeakable_horrors` | Terrifying beings or scenes. | Alias of `orangesunshine:visual/shadow_people` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:visual/vibrating_vision` | Vision shakes or vibrates quickly. | High-frequency UV jitter in F1 plus the existing camera tremble. It moves pixels, it does not change luminance. | F1, CAM | `W.Vibrate` | Vibrate 0.002i. Camera tremble 1.5 degrees * i. Jitter at most 12 Hz. | C1 | rewrite |
| `orangesunshine:visual/visual_acuity_enhancement` | Vision looks sharper, crisper and more detailed. | Unsharp mask against the L-chain blur, plus the restored 1.16.5 BUMPY relief term (4 neighbour taps). | L, F2 | `C.Sharpen`, `C.Bumpy` | Sharpen 0.8i. Bumpy 0.5i. | C3 | rewrite |
| `orangesunshine:visual/visual_acuity_suppression` | Vision is blurred and out of focus. | L-chain blur mixed by a depth-of-field mask focused on the crosshair depth. Psychedelicraft `ps_blur` and `depth_of_field` merged. | L, F2 | `C.AcuityBlur`, `C.FocusDepth`, `C.UseDepth` | AcuityBlur i. Focus band narrows as i rises. | C3 | rewrite |
| `orangesunshine:visual/visual_disconnection` | The visual field detaches into digital or structural forms. Wiki levels 1-4. | Psychedelicraft `digital` (bits texture, pixel grid, palette reduction). Levels 2-3 add depth-coloured structure, level 4 adds recursion. | F2 | `C.DigitalAmount`, `C.DigitalLevel` | L = ceil(4i). Grid 4 px to 16 px. Palette 32 to 4 colours. | C2 | keep |
| `orangesunshine:visual/visual_drifting` | Surfaces breathe, flow, melt and morph. Wiki levels 1-4 (peripheral, direct, distinct, all-encompassing). | Screen-space displacement in F1: restored 1.16.5 flow-map `distort_flow` (water), Psychedelicraft heat and underwater distortion, and the 1.16.5 world waves (small, big, wiggle, distant deformation) driven by depth. | F1 | `W.DriftAmp`, `W.DriftLevel`, `W.WaveSmall`, `W.WaveBig`, `W.WaveWiggle`, `W.DistantDeform`, `W.FlowAmount` | L = ceil(4i): amplitude 0.002 with a peripheral mask, then 0.004, 0.010, 0.02 over the full field. Under water, FlowAmount adds the underwater flow map. | C1 | rewrite |
| `orangesunshine:visual/visual_haze` | A soft glowing haze lies over the scene. | Mix toward the L-chain bloom buffer with a luminance lift (Psychedelicraft `ps_bloom`). | L, F2 | `C.Haze`, `L.Threshold` | Haze 0.5i. | C3 | rewrite |

## 5. Auditory effects

| ID | Wiki look | Technique | Pass | Uniforms | Intensity mapping | Cost | Status |
|---|---|---|---|---|---|---|---|
| `orangesunshine:auditory/auditory_enhancement` | Sounds seem clearer, sharper and more detailed. | Linear gain applied to the result of `SoundEngine.calculateVolume`. Replaces the old `SOUND_VOLUME` multiply, whose math made quiet sounds louder when the modifier exceeded 1. | SND | none | Gain 1 + 0.5i, result clamped to 1. | C0 | rewrite |
| `orangesunshine:auditory/auditory_distortion` | Sounds echo, warp and change pitch. | Pitch wobble on the result of `SoundEngine.calculatePitch`. Quiet delayed echoes through `SoundManager.playDelayed`. Optional EFX low-pass where the OpenAL device has `ALC_EXT_EFX`. | SND | none | Pitch +/- 8% * i, period 4 s. Echo chance i per sound, delay 4-10 ticks, volume 0.4, at most 4 echoes per second. | C0 | new |
| `orangesunshine:auditory/auditory_hallucinations` | Hearing sounds that are not there. | Positional vanilla sounds near the player from a palette that grows with level. | SND | none | L = ceil(3i): 1 ambience (cave, wind), 2 footsteps and doors, 3 voices (villager, zombie, `ChatBot` subtitles). Chance 0.002 + 0.02i per tick, 4-12 blocks away. | C0 | new |
| `orangesunshine:auditory/auditory_hallucination` | (Singular spelling used on some pages.) | Alias of `orangesunshine:auditory/auditory_hallucinations` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:auditory/auditory_suppression` | Sounds become muffled and quiet. | Gain reduction in the same volume hook, plus the EFX low-pass where available. Holds the legacy `SOUND_VOLUME` values below 1. | SND | none | Gain 1 - 0.6i. | C0 | new |
| `orangesunshine:auditory/auditory_acuity_suppression` | Sounds lose clarity. | Alias of `orangesunshine:auditory/auditory_suppression` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:auditory/ringing_in_ears` | A ringing tone. (Listed under Cognitive on one page.) | Alias of `orangesunshine:auditory/auditory_distortion` | n/a | n/a | n/a | n/a | omitted |

## 6. Physical effects

Server modules apply `AttributeModifier`s with fixed IDs `orangesunshine:effect/<name>`. They update a modifier only when its amount changes by more than 0.001, and they remove it at intensity 0. Client modules run on the camera, hand, pose or particles.

| ID | Wiki look | Technique | Pass | Uniforms | Intensity mapping | Cost | Status |
|---|---|---|---|---|---|---|---|
| `orangesunshine:physical/stimulation` | Feeling energetic and driven to move. | Attribute modifiers: `MOVEMENT_SPEED`, `ATTACK_SPEED`, `BLOCK_BREAK_SPEED`. Replaces the `getDestroySpeed` mixin and the legacy `SPEED` and `DIG_SPEED` modifiers. | SRV | none | +25% / +20% / +30% * i (`ADD_MULTIPLIED_BASE`). | C0 | keep |
| `orangesunshine:physical/strength_enhancement` | Stronger blows and a stronger grip. (Game-only effect for steroids. The wiki has no page. Added in reconcile.) | Attribute modifier `ATTACK_DAMAGE`. | SRV | none | +30% * i (`ADD_MULTIPLIED_BASE`). | C0 | new |
| `orangesunshine:physical/sedation` | Low energy, heavy limbs, wanting to rest. | Negative speed modifiers, extra food exhaustion (legacy `DROWSYNESS`), and an F2 vignette with slow blinks. Replaces the GUI fill `TirednessScreenEffect`. | SRV, F2 | `C.Vignette` | Speed -30% * i. Vignette 0.5i. Blink above i = 0.6, at most 0.2 Hz. | C1 | rewrite |
| `orangesunshine:physical/motor_control_loss` | Loss of balance, precision and coordination. | Existing hand tremble, head-motion inertia and random jump or swing (legacy `HAND_TREMBLE`, `HEAD_MOTION_INERTNESS`, `JUMP_CHANCE`, `PUNCH_CHANCE`), plus the restored player-model arm and head tremor (`DrugPoseRenderState`). | CAM, ENT | none | Tremor 4 degrees * i. Jump and swing chance 0.01i per tick. | C0 | keep |
| `orangesunshine:physical/nausea` | Unease in the stomach and an urge to vomit. | Slow camera roll sway. At high intensity it triggers the existing `Stomach` vomit. Replaces the nether-portal sprite of `AlcoholOverlayScreenEffect`. | CAM, SRV | none | Roll +/- 3 degrees * i, period 4 s. Vomit chance 0.0005 per tick above i = 0.8. | C0 | new |
| `orangesunshine:physical/appetite_suppression` | Less hunger and less interest in food. | Existing `Stomach` hunger suppression. | SRV | none | Food exhaustion * (1 - 0.7i). | C0 | keep |
| `orangesunshine:physical/appetite_enhancement` | Strong hunger. | Extra food exhaustion. | SRV | none | +0.02i exhaustion per tick. | C0 | new |
| `orangesunshine:physical/increased_bodily_temperature` | Feeling hot. | Psychedelicraft heat shimmer (noise texture) in F1, driven from the legacy warmth drug. Replaces the warmth part of `EnvironmentalScreenEffect`. | F1 | `W.HeatAmount` | HeatAmount 0.8i. | C1 | keep |
| `orangesunshine:physical/temperature_regulation_suppression` | The body cannot hold its temperature. | In cold biomes (`Biome.coldEnoughToSnow` at the player position) frozen ticks build up. | SRV | none | +1 frozen tick every round(2 / i) ticks, capped at the vanilla freeze threshold. | C0 | new |
| `orangesunshine:physical/pain_relief` | Aches and pain fade. | Hurt camera shake scaled down by a hook on the hurt-time value read inside `GameRenderer.bobHurt`. | CAM | none | Shake * (1 - 0.8i). | C0 | new |
| `orangesunshine:physical/physical_euphoria` | Pleasure and comfort through the body. | Slow extra healing while food is at least 6. | SRV | none | +1 health every round(400 - 300i) ticks. | C0 | new |
| `orangesunshine:physical/increased_heart_rate` | A fast, strong heartbeat. | Existing heartbeat sound (`DrugMusicManager`), plus a vignette pulse at the heart rate. | SND, F2 | `C.Vignette` | Rate 1.2 + 1.3i Hz (below 3 Hz). Pulse depth 0.15i. | C1 | keep |
| `orangesunshine:physical/increased_perspiration` | Heavy sweating. | Client drip particles (`ParticleTypes.FALLING_WATER`) at the head. | CAM | none | Up to 2i particles per tick. | C0 | new |
| `orangesunshine:physical/pupil_dilation` | Wide pupils: bright light and glare. | Exposure lift, a lower bloom threshold (glare) and a share of the acuity sharpening. Cocaine's visual identity. | L, F2 | `C.Exposure`, `C.Glare`, `C.Sharpen` | Exposure 0.35i. Glare 0.5i. Sharpen += 0.3i. | C3 | new |
| `orangesunshine:physical/pupil_constriction` | Small pupils: dim vision. | Alias of `orangesunshine:visual/brightness_alteration` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/dizziness` | A spinning or swaying feeling. | Existing camera wobble (legacy `VIEW_WOBBLYNESS`) plus a player-model head tilt. | CAM, ENT | none | Wobble 5 degrees * i. Head tilt 10 degrees * i. | C0 | keep |
| `orangesunshine:physical/respiratory_depression` | Slow, shallow breathing. | Existing breathing sound (legacy `BREATH_*`), plus faster air loss under water. | SND, SRV | none | Breath rate * (1 - 0.5i). Extra air loss 1 per round(4 / i) ticks. | C0 | rewrite |
| `orangesunshine:physical/perception_of_bodily_lightness` | The body feels light or weightless. | `GRAVITY` and `SAFE_FALL_DISTANCE` modifiers. Replaces the legacy `WEIGHTLESSNESS` camera drift input. | SRV | none | Gravity -40% * i. Safe fall +4i blocks. | C0 | rewrite |
| `orangesunshine:physical/perception_of_bodily_heaviness` | The body feels heavy. | `GRAVITY` and `JUMP_STRENGTH` modifiers. | SRV | none | Gravity +25% * i. Jump -30% * i. | C0 | new |
| `orangesunshine:physical/changes_in_felt_gravity` | Gravity seems to change direction or strength. | Alias of `orangesunshine:physical/perception_of_bodily_lightness` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/muscle_spasms` | Involuntary muscle jerks. | Alias of `orangesunshine:physical/motor_control_loss` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/muscle_contractions` | Muscles tense on their own. | Alias of `orangesunshine:physical/motor_control_loss` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/muscle_tremors` | Shaking hands and limbs. (Added in reconcile.) | Alias of `orangesunshine:physical/motor_control_loss` (its hand tremble) | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/physical_disconnection` | Detachment from the body. | Alias of `orangesunshine:physical/motor_control_loss` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/physical_fatigue` | Tired, weak body. | Alias of `orangesunshine:physical/sedation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/stamina_enhancement` | Physical endurance increases. | Alias of `orangesunshine:physical/stimulation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/photophobia` | Light feels painfully bright. | Alias of `orangesunshine:physical/pupil_dilation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/optical_sliding` | The visual field seems to slide. | Alias of `orangesunshine:visual/visual_drifting` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/seizure` | A seizure. | No-flash collapse event (decided, owner 2026-12-03). Strong camera shake, a screen dim that narrows into a vignette, muffled sound, input lock and a forced crouch or prone pose for a few seconds, then a short dazed phase. Plan 3 triggers it (chance and cooldown) by setting the intensity for the collapse. No luminance swing exceeds the 3 Hz limit (R23). | CAM, F2, SND, HUD | `C.Vignette`, `C.Darken` | Shake amplitude 6 degrees * i, vignette 0.9i, `auditory_suppression` style gain * (1 - 0.7i). Input lock and forced pose while i > 0. Dim and vignette ease in and out over 10 ticks. | C1 | new |
| `orangesunshine:physical/dehydration` | Dry mouth and thirst. | None: the game has no thirst need, and food already maps to appetite. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/increased_blood_pressure` | Raised blood pressure. | None: no perceivable game channel. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/difficulty_urinating` | Trouble passing urine. | None: bodily function with no game analogue. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/spontaneous_bodily_sensations` | Tingling and sensations without a cause. | None: no tactile channel. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/tactile_enhancement` | Touch feels stronger. | None: no tactile channel. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/orgasm_suppression` | Reduced sexual pleasure. | None: out of scope for the game. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/constipation` | Bowel slowdown. | None: bodily function with no game analogue. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:physical/vasoconstriction` | Narrowed blood vessels. | None: no perceivable game channel. | n/a | n/a | n/a | n/a | omitted |

## 7. Cognitive effects

| ID | Wiki look | Technique | Pass | Uniforms | Intensity mapping | Cost | Status |
|---|---|---|---|---|---|---|---|
| `orangesunshine:cognitive/language_suppression` | Reduced ability to use and understand language. | Outgoing chat distortion (existing `MixinChatScreen` and `MessageDistorter`) plus incoming chat distortion through `ChatComponent.addMessage(Component, MessageSignature, GuiMessageTag)`. | HUD | none | Distorted share of words 0.6i. | C0 | rewrite |
| `orangesunshine:cognitive/time_distortion` | Time is hard to track and feels distorted. | Clock item drift: offset added to the result of `Time.calculate` (`net.minecraft.client.renderer.item.properties.numeric.Time`). | HUD | none | Offset 0.25 turn * i * sin(2 pi t / 64). | C0 | new |
| `orangesunshine:cognitive/thought_loops` | The same thoughts and moments repeat. | The last received chat line is shown again, greyed, after 8-20 s. | HUD | none | Repeat chance i per received line. At most 1 repeat per 8 s. | C0 | new |
| `orangesunshine:cognitive/memory_suppression` | Short-term memory and sense of self fade. | Hotbar and container slots are drawn obscured: a cancel hook on `Gui.renderSlot` and on `AbstractContainerScreen.renderSlot(GuiGraphics, Slot, int, int)`, on a slot schedule hashed from slot index and time. | HUD | none | Obscured share 0.8i. The schedule changes every 2 s. | C0 | new |
| `orangesunshine:cognitive/synaesthesia` | Sounds are seen as colours. | A `SoundEventListener` turns each played sound into a hue (from pitch) and a pulse that feeds the F2 tint. | SND, F2 | `C.TintAmount`, `C.TintColor` | Pulse 0.3i, decay 0.4 s, at most 3 pulses per second. | C1 | new |
| `orangesunshine:cognitive/increased_music_appreciation` | Music becomes more enjoyable and moving. | Existing drug music (`DrugMusicManager`, `ClientDrugMusicManager`). | SND | none | Music volume i * `drugMusicVolume`. | C0 | keep |
| `orangesunshine:cognitive/ego_death` | Complete loss of the sense of self. | Alias of `orangesunshine:cognitive/memory_suppression` (its top of range) | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/amnesia` | Loss of memory. | Alias of `orangesunshine:cognitive/memory_suppression` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/cognitive_disconnection` | Detachment from thought. | Alias of `orangesunshine:cognitive/memory_suppression` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/deja_vu` | The present feels already lived. | Alias of `orangesunshine:cognitive/thought_loops` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/dream_potentiation` | Dreams become vivid. | Alias of `orangesunshine:visual/internal_hallucination` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/autonomous_voice_communication` | Talking with a voice that seems independent. | Alias of `orangesunshine:visual/autonomous_entities` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/perceived_exposure_to_inner_mechanics_of_consciousness` | Seeing the machinery of one's own mind. | Alias of `orangesunshine:visual/geometry` (level 8B) | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/anxiety` | Worry and unease. | Alias of `orangesunshine:physical/increased_heart_rate` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/paranoia` | Feeling watched or threatened. | Alias of `orangesunshine:visual/shadow_people` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/feelings_of_impending_doom` | A sense that something terrible will happen. | Alias of `orangesunshine:visual/shadow_people` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/delusion` | Fixed false beliefs about reality. | Alias of `orangesunshine:visual/external_hallucination` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/psychosis` | Loss of contact with reality. | Alias of `orangesunshine:visual/external_hallucination` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/delirium` | Confused, hallucinatory state. | Alias of `orangesunshine:visual/external_hallucination` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/confusion` | Difficulty thinking clearly. | Alias of `orangesunshine:cognitive/language_suppression` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/thought_disorganization` | Thoughts lose order. | Alias of `orangesunshine:cognitive/language_suppression` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/thought_deceleration` | Slowed thinking. | Alias of `orangesunshine:physical/sedation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/sleepiness` | Wanting to sleep. | Alias of `orangesunshine:physical/sedation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/thought_acceleration` | Racing thoughts. | Alias of `orangesunshine:physical/stimulation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/wakefulness` | Staying awake without feeling sleepy. | Alias of `orangesunshine:physical/stimulation` | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/compulsive_redosing` | Urge to take more. | None: a substance-engine concern (Plan 3 craving and tolerance), not a perceptual module. | n/a | n/a | n/a | n/a | omitted |
| `orangesunshine:cognitive/cognitive_euphoria` | Well-being, joy and elation. | None: an inner feeling with no honest game channel (section 12 class A). | n/a | n/a | n/a | n/a | omitted |

## 8. Legacy modifier bridge

Until Plan 3 replaces it, `LegacyEffectMapping` (common) turns the current `DrugProperties` into intensities. It is the default `ServerEffectSource` and `ClientEffectSource`. `DrugProperties.getModifier` and the colour functions allocate, so the bridge evaluates them once per tick into two cached snapshots (previous and current tick). The client source then interpolates the snapshots by partial tick, which keeps the render path free of allocation. `clamp01` limits a value to 0 to 1.

| Legacy input | Effect | Formula |
|---|---|---|
| `Drug.SPEED`, `Drug.DIG_SPEED` (default 1) | `physical/stimulation`, `physical/sedation` | clamp01((m - 1) / 0.25), clamp01((1 - m) / 0.3) |
| `Drug.SOUND_VOLUME` (default 1) | `auditory/auditory_enhancement`, `auditory/auditory_suppression` | clamp01((m - 1) / 0.5), clamp01((1 - m) / 0.6) |
| `Drug.BREATH_VOLUME` | `physical/respiratory_depression` | clamp01(m) |
| `Drug.HEART_BEAT_VOLUME` | `physical/increased_heart_rate` | clamp01(m) |
| `Drug.JUMP_CHANCE`, `Drug.PUNCH_CHANCE`, `Drug.HAND_TREMBLE_STRENGTH`, `Drug.HEAD_MOTION_INERTNESS` | `physical/motor_control_loss` | combined with `add`, chances scaled by 100 |
| `Drug.WEIGHTLESSNESS` | `physical/perception_of_bodily_lightness` | clamp01(m) |
| `Drug.HUNGER_SUPPRESSION` | `physical/appetite_suppression` | clamp01(m) |
| `Drug.DROWSYNESS` | `physical/sedation` | clamp01(m), combined with `add` |
| `Drug.VIEW_TREMBLE_STRENGTH` | `visual/vibrating_vision` | clamp01(m) |
| `Drug.VIEW_WOBBLYNESS` | `physical/dizziness` | clamp01(m) |
| `Drug.DOUBLE_VISION` | `visual/double_vision` | clamp01(m) |
| `Drug.COLOR_HALLUCINATION_STRENGTH` | `visual/colour_shifting` | clamp01(m) |
| `Drug.MOVEMENT_HALLUCINATION_STRENGTH` | `visual/visual_drifting` | clamp01(m) |
| `Drug.CONTEXTUAL_HALLUCINATION_STRENGTH` | `visual/external_hallucination`, `visual/transformations` | clamp01(m) each |
| `Drug.SUPER_SATURATION_HALLUCINATION_STRENGTH` | `visual/colour_enhancement` | clamp01(m) |
| `Drug.DESATURATION_HALLUCINATION_STRENGTH` | `visual/colour_suppression` | clamp01(m) |
| `Drug.INVERSION_HALLUCINATION_STRENGTH` | `visual/colour_replacement` | clamp01(m) |
| `Drug.BLOOM_HALLUCINATION_STRENGTH` | `visual/visual_haze`, `visual/diffraction` | clamp01(m), 0.5 * clamp01(m) |
| `Drug.MOTION_BLUR` | `visual/tracers` | clamp01(m) |
| `Drug.CONTRAST_COLORIZATION` colour function | `visual/colour_tinting` and `EffectSink.setTintRgb` | alpha of the result, evaluated once per client tick (it returns a new `float[]`) |
| `Drug.BLOOM` colour function | `visual/diffraction` | alpha of the result, evaluated once per client tick |
| per-drug overlay colours in `DrugVisualOverlay`, `PowerOverlayScreenEffect`, `WarmthOverlayScreenEffect` | `visual/colour_tinting` and `setTintRgb` | the overlay alpha, colour copied into `LegacyEffectMapping.TINTS` |
| `DrugType.ALCOHOL` value | `physical/nausea`, `physical/dizziness` | 0.8 v, 0.6 v |
| `DrugType.WARMTH` value | `physical/increased_bodily_temperature` | clamp01(1.15 v) |

The exact `Drug` field names are checked against `Drug.java` in Plan 4 Task 3. A modifier with no row here keeps its current non-visual use and gets a row when Plan 3 retires it.

## 9. Shader asset disposition

| Asset (today) | Disposition |
|---|---|
| `post/heat_distortion`, `post/underwater_distortion`, `post/distortion_map`, `post/double_vision`, 1.16.5 `distort_flow`, 1.16.5 `world.vsh` waves | merged into `fx/visual_drifting.glsl`, `fx/double_vision.glsl`, `fx/heat.glsl` (F1) |
| `post/kaleidoscope_recursion`, 1.16.5 `kaleidoscope`, 1.16.5 `recursion` | split into `fx/symmetry.glsl` (F1) and `fx/recursion.glsl` (F2, Droste) |
| `post/simple_effects`, `post/simple_effects_depth`, 1.16.5 `color_convolve`, 1.16.5 `depth` (HUE_AMPLITUDE) | `fx/colour.glsl` (F2) |
| `post/ps_bloom`, `post/ps_colored_bloom`, `post/ps_blur`, `post/ps_blur_noise`, `post/depth_of_field` | `os_downsample`, `os_blur` (L chain) and `fx/blur_mix.glsl`, `fx/diffraction.glsl` (F2) |
| 1.16.5 `bumpy` | `fx/acuity.glsl` (F2) |
| `post/digital`, `post/digital_depth`, `include/apply_digitize.glsl`, `include/reduce_pallete.glsl`, `include/pixelate.glsl` | `fx/digital.glsl` (F2) |
| 1.12.2 radial blur | `fx/radial_blur.glsl` (F2) |
| `include/*.glsl` colour helpers (rotated, intensified, desaturated, inverted colour, random, linear) | moved into `fx/common.glsl` |
| `post/blit`, `post/*.json`, `program/*`, `geometry/*` | removed |
| `core/rendertype_zero_matter.*` | kept, ported to a 1.21.11 `RenderPipeline` (zero matter is not a drug effect) |
| textures `assets/minecraft/textures/effect/orangesunshine/{bits,heat_distortion_noise,water_distortion}.png` | moved to `assets/orangesunshine/textures/effect/` |

## 10. Per-era wrapper strategy (spec 11.3)

- **Canonical bodies.** Each module's GLSL lives once in `assets/orangesunshine/shaders/include/fx/<module>.glsl` as pure functions. A body has no `#version`, no `uniform`, `in` or `out` declarations, and takes all parameters as function arguments. It uses only `texture()` and GLSL features common to 150 and 330.
- **Thin hand-written wrappers.** Each pass has one wrapper per era. The R2 wrapper (`shaders/post/os_<pass>.fsh`, `#version 330`) declares the std140 block, the samplers, `in vec2 texCoord` and `out vec4 fragColor`, imports the bodies with `#moj_import <orangesunshine:fx/<module>.glsl>` and calls them. The R1 wrapper (GLSL 150, plain uniforms, program JSON) arrives in Plan 7. The R3 wrapper (ShaderC: `#version` first, `#include`, explicit locations) arrives with the 26.x node. With 7 pass shaders and 3 eras, generation by a Gradle task is not worth its cost, so the builder's call is hand-written wrappers.
- **Checks.** `FxIncludeHygieneTest` rejects any `#version`, `uniform`, `in ` or `out ` declaration in `include/fx/`. `ShaderLayoutConsistencyTest` parses every R2 wrapper block and compares names and order with `UberLayout`.

## 11. Iris and Sodium

- **Detection.** `IrisCompat` lives in each loader module, compiles against the Iris API (`compileOnly`), and loads only when `isModLoaded("iris")` is true. It answers `IrisApi.getInstance().isShaderPackInUse()` once per frame through `ClientHelper.shaderPackActive()`. The Iris API is not on disk on this machine. Its class and method names are checked at execution against the jar from the common-mods profile.
- **Quality.** `QualityResolver.resolve(config, shaderPackActive)` returns `visual.shaderPackEffects` when a pack is active, otherwise `visual.effectQuality`.

| Mode | Screen passes | Depth terms | Low-res chain | Temporal (tracers, frame hold) | CPU, entity, sound, HUD modules |
|---|---|---|---|---|---|
| `FULL` | F1, F2, F3 and L as needed | yes | yes | yes | yes |
| `REDUCED` | `os_composite_reduced` only | no | no | no | yes |
| `OFF` | none | no | no | no | yes |

- **Defaults.** `visual.effectQuality = FULL`. `visual.shaderPackEffects = REDUCED` until the Plan 4 shaderpack test decides. Under a pack the main depth texture may not hold scene depth, so `REDUCED` drops every depth term.
- **Pipelines.** Post passes are not assigned to Iris programs. They run after Iris writes its final image to the main target. The zero-matter entity pipeline is assigned with `IrisApi.assignPipeline(RenderPipeline, IrisProgram)` where that method exists. How post passes composite over an Iris pack is unverified (spec 11.4). Plan 4 tests it with a self-authored pass-through pack.
- **Sodium.** No mixin touches terrain or chunk rendering. The mixins target `GameRenderer`, `LevelRenderer.extractVisibleEntities`, `LivingEntityRenderer`, `AvatarRenderer`, `HumanoidModel`, `Camera`, `Gui`, `ChatScreen`, `ChatComponent`, `SoundEngine` and the clock property. Hallucination entities are client-only, so Entity Culling never sees them. They are frustum-culled by the mod itself.
- **Config keys removed.** `shader2DEnabled`, `shader3DEnabled`, `doHeatDistortion`, `doWaterDistortion`, `doMotionBlur`, `sunFlareIntensity`, `shadowPixelsPerChunk`, `waterOverlayEnabled`, `dof*` and `debugDisable*` give way to `effectQuality`, `shaderPackEffects`, `photosensitivitySafe` and `visualEffectIntensity` (a global multiplier, kept).

## 12. Omission index (long tail)

Every effect below appears on a researched substance page and has no module. `Effects.isKnown` returns true for these IDs, so Plan 3 data may list them without a build error. An ID that is in no table and not here is unknown, and Plan 3 datagen rejects it.

Each bullet names a category and a reason class. Every backticked name in it becomes `orangesunshine:<category>/<name>`.

Reason classes: **A** inner feeling or thought content with no honest game channel. **B** bodily function or vital sign with no game analogue. **C** sensory channel the game does not have (touch, smell, taste). **D** out of scope for the game.

- **Physical (B):** `abnormal_heartbeat`, `body_odor_alteration`, `bowel_movements`, `brain_zaps`, `bronchodilation`, `cough_suppression`, `darker_urine`, `decreased_blood_pressure`, `decreased_bodily_temperature`, `decreased_heart_rate`, `delirium_tremens`, `diarrhea`, `dry_mouth`, `excessive_yawning`, `frequent_urination`, `headache_suppression`, `headaches`, `increased_salivation`, `insomnia`, `itchiness`, `mouth_numbing`, `muscle_cramps`, `muscle_relaxation`, `muscle_tension`, `nausea_suppression`, `neurogenesis`, `neuroplasticity`, `neurotoxicity`, `rapid_breathing`, `red_eye`, `restless_legs`, `runny_nose`, `seizure_suppression`, `skin_flushing`, `sleep_paralysis`, `stomach_bloating`, `stomach_cramps`, `sudden_loss_of_consciousness_when_walking`, `teeth_grinding`, `vasodilation`, `watery_eyes`.
- **Physical (A):** `bodily_control_enhancement`, `physical_autonomy`, `spatial_disorientation`.
- **Physical (C):** `bodily_pressures`, `changes_in_felt_bodily_form`, `gustatory_enhancement`, `gustatory_hallucination`, `olfactory_enhancement`, `olfactory_hallucination`, `photosensitivity`, `spontaneous_physical_sensations`, `spontaneous_tactile_sensations`, `tactile_hallucination`, `tactile_suppression`.
- **Physical (D):** `decreased_libido`, `increased_libido`, `temporary_erectile_dysfunction`.
- **Cognitive (A):** `addiction_suppression`, `analysis_enhancement`, `analysis_suppression`, `anxiety_suppression`, `catharsis`, `cognitive_dysphoria`, `cognitive_fatigue`, `conceptual_thinking`, `creativity_enhancement`, `creativity_suppression`, `depersonalization`, `depression`, `depression_reduction`, `derealization`, `disinhibition`, `dream_suppression`, `ego_inflation`, `ego_replacement`, `emotion_enhancement`, `emotion_suppression`, `empathy_affection_and_sociability_enhancement`, `enhancement_and_suppression_cycles`, `euthymia`, `existential_self_realization`, `feelings_of_eternalism`, `feelings_of_interdependent_opposites`, `feelings_of_self_design`, `focus_enhancement`, `focus_suppression`, `identity_alteration`, `immersion_enhancement`, `increased_sense_of_humor`, `information_processing_suppression`, `introspection`, `irritability`, `laughter_fits`, `mania`, `memory_enhancement`, `memory_formation_enhancement`, `mindfulness`, `motivation_enhancement`, `motivation_suppression`, `multiple_thought_streams`, `near_death_experience`, `novelty_enhancement`, `personal_bias_suppression`, `personal_meaning_enhancement`, `personality_regression`, `feelings_of_predeterminism`, `rebound_anxiety`, `rejuvenation`, `residual_sleepiness`, `simultaneous_emotions`, `spirituality_enhancement`, `suggestibility_enhancement`, `suggestibility_suppression`, `thought_connectivity`, `thought_organization`, `unity_and_interconnectedness`, `visual_temporal_spatial_cognitive_distortion`.
- **Cognitive (D):** `decreased_libido`, `increased_libido`, `suicidal_ideation`.

Added in reconcile (2026-12-03): rapid_breathing (physical, B) and feelings_of_predeterminism (cognitive, A). The feature spec needed both.

Variant spellings on substance pages (`Seizures`, `Delusions`, `Headache`, `Stomach cramp`, `Restless leg syndrome`, `Ego loss`, `Euphoria`, `Laughter`, `Perception of eternalism`, `Perception of self-design`, `Time Distortion`, `Dry Mouth`, combined labels such as `Anxiety & Paranoia`) are normalised by Plan 3 to the canonical IDs above before lookup.
