# Art batch 3: juniper wood, machines and fluids

Status: **draft, awaiting owner review** (branch `remaster-art`, not merged).
Date: 2026-12-03
Direction: spec section 13, "16x true-to-life". The juniper set should read as a real juniper
(shaggy reddish-brown bark, red-cedar heartwood, blue-green scale foliage, blue berry cones). The
machines should read as believable lab and workshop equipment in vanilla style, keeping each
silhouette and the model UV layout. The fluids keep their size, frame count and `.mcmeta`, and
follow the vanilla water animation conventions. Texture-only change: no model, blockstate,
`.mcmeta` or Java file was edited.

## What to look at

| What | File |
|---|---|
| Contact sheet: one card per model family. Per texture: original (4x, 1x), new (8x, 1x, big textures fitted), then one mock render per model set. Fluids: one row each with frames and tinted GUI tanks | `art/batches/batch-3.png` |
| Manifest for the tools | `art/batches/batch-3.json` |
| Drawing code (one function per texture) | `art/tools/blocks3.py` |

Counts: 74 textures for 41 ids, written to 74 files.

- Juniper wood: 12 block textures (log, log top, stripped log and top, the unused pale stripped
  top, planks, leaves, fruiting leaves, sapling, door top and bottom, trapdoor).
- Juniper entities: 4 (boat, chest boat, sign, hanging sign).
- Machines and utility blocks: 32 (drying table, iron drying table, fridge, compound extractor,
  compound compressor, distillery, flask, mixing table, wooden vat, bottle rack, tray, mortar and
  pestle, Bunsen burner, lattice, rift jar, glitch).
- Fluids: 26 (13 `*_still` at 16x512 and 13 `*_flow` at 32x1024, 32 frames each).
- Kinds: 27 opaque, 18 cutout (alpha 0 or 255), 29 translucent (fluids and glass).

Out of scope, unchanged: crops, plants, ores, items, GUIs (also `gui/hanging_signs/juniper.png`),
other entities, Dr. Fleur, and the `textures/fluid/*.png` item fluid textures.

The mocks are approximate: orthographic, no ambient occlusion, no tint, and alpha is cut at 128,
so translucent glass and fluids show as either clear or solid. Orientable blocks show the front
(north). The boat, chest boat and signs are drawn as approximate boxes from the vanilla box UV
layout, not with the real entity models.

## Decisions to confirm

- **Fluid colours.** Every runtime use of the fluid textures multiplies them by the fluid colour
  (`FluidBoxRenderer.FluidAppearance`: GUI tanks, flask and mash tub contents). Following the
  "tinted at runtime, keep grayscale" rule, 10 of 13 fluids are now neutral grey ramps (scope
  `batch3`, `fluid_grey`) at a level chosen so that texture x tint gives the real colour, for
  example beer 0xfeaa08 x 91 % grey = lager amber. The originals were coloured, so the old tanks
  were doubly coloured (beer showed deep orange). The contact sheet shows the old and new tanks.
- **Red fluids.** Wine, ketchup and tomato juice get the orange tint 0xfeaa08 / 0xffaa08 in code.
  A grey texture would turn them orange, so they keep a red texture (own ramps `fluid_wine`,
  `fluid_ketchup`, `fluid_tomato_juice`) that the tint turns into the real red. The tint blue
  channel is 8 of 255, so wine stays a brownish deep red. See model change 6 for the clean fix.
- **Alpha.** Each fluid keeps the median alpha of its original (clear about 45, tea about 110,
  ketchup 255, the others 125 to 240), as one constant per texture.
- **Animation.** Still textures: tileable cosine ripples (period 16 px, 32 frames, seamless
  loop) as vanilla `water_still`. Beer and cider get bubbles rising 0.5 px per frame, tomato juice
  and slurry pulp or sediment drifting 0.5 px per frame, coffee a slow lit sheen, ketchup slow
  broad folds, rice wine cloudy swirls. Flow textures: the same material in vertical streaks
  scrolling down 1 px per frame (32-frame loop).
- **Glass.** The distillery and flask sight-glass panes and the mixing-table beaker panes were
  alpha 0 in the originals. They are now pale glass with partial alpha (about 56 to 64), with an
  opaque brass bezel, a glare streak, condensation drops and (boiler only) an amber liquid level.
  In the TRANSLUCENT layer (distillery, flask) this tints what is behind the glass. The mixing
  table renders SOLID today, so its beaker panes show as frosted glass until model change 2.
- **Leaves.** The leaves models have `tintindex: 0`, but no block colour provider is registered,
  so the tint is white. The leaves stay full colour (blue-green), cutout as vanilla leaves.
- **Stripped juniper.** Was flat dark brown. Now red-cedar heartwood with cream sapwood streaks
  (the real colour of peeled juniper). The hanging sign uses this material, as vanilla does.
- **Palette.** `extract_palette.py` adds 32 colours with `"scope": "batch3"` (copper 4, red
  cedar 3, fluid greys 13, red fluids 12, under `batch3_ramps`). They are only loaded with
  `Palette(scopes=("batch3",))`. The first 130 colours, `ramps` and `block_ramps` are unchanged.
- **Unused textures, redrawn anyway.** `drying_table.png`, `extractor_front_on.png` (running
  extractor), `pale_stripped_juniper_log_top.png` and `rift_jar.png` are not referenced by any
  model or blockstate. They are redrawn in the new style with their original layout.
- **Lattice.** The texture is shared with the batch-2 `wine_grape_lattice` and
  `morning_glory_lattice` models. `batches/batch-2.png` was not rebuilt, so its lattice mocks still
  show the old lattice.
- **Wooden vat.** `wooden_vat.png` is also used by the `mash_tub_edge` and `placed_drink`
  blockstates (through the `wooden_vat` model).

## Model changes requested

Not made (texture-only batch). Each one is needed only for the art to read as drawn.

1. **Iron drying table front.** `models/block/iron_drying_table.json` inherits
   `front = drying_table_side` from its parent, so the iron table shows the wooden side on its
   front. Override `"front": "orangesunshine:block/iron_drying_table"`.
2. **Mixing table render layer.** Add `MIXING_TABLE` to `ChunkSectionLayer.TRANSLUCENT` (or
   `CUTOUT`) in `PSRenderers.blockRenderLayers()`. In the SOLID layer the beaker panes are opaque.
3. **Extractor lit state.** `extractor_front_on.png` exists, but no blockstate uses it. A lit
   blockstate property and a model with `"front": "orangesunshine:block/extractor_front_on"`
   would show the running extractor.
4. **Rift jar item.** The item uses the vanilla glass bottle and the block model only a glass
   particle (the block entity renders `entity/rift_jar`). The redrawn `block/rift_jar.png` could
   serve as the item texture.
5. **Fluid `.mcmeta`.** `tomato_juice_still.png.mcmeta` has no `"frametime": 2`, so it animates
   twice as fast as the other still textures. The `*_flow` textures are not used at runtime
   (`DrugFluid.getFlowTexture` returns the still texture, and fluids in the world use the vanilla
   water textures). Either use them or drop them.
6. **Fluid tint (Java).** Red wine, ketchup and tomato juice use the orange 0xfeaa08 / 0xffaa08
   tint. With their own red tints (for example wine 0x5a0f1c, ketchup 0xa8180e, tomato juice
   0xb8281c), these three textures could become plain grey like the others.
7. **Leaves tint.** `juniper_leaves` and `fruiting_juniper_leaves` have `tintindex: 0` but no
   colour provider. Fine as is. If a foliage colour provider is added later, the textures must be
   made grey first.
8. **Optional:** `gui/hanging_signs/juniper.png` (hanging sign edit screen) is a GUI texture and
   is out of scope. It still shows the old stripped juniper colour.

## Sprites I am unsure about

- `juniper_log`: the shaggy strips can read as a brick or plank pattern at 1x.
- `stripped_juniper_log`: big colour change (dark brown to red cedar), confirm the direction.
- `entity/signs/hanging/juniper`: wood sampled from the stripped texture, check the board at 1x.
- `lattice`: reads as diagonal stripes more than crossed laths.
- `compound_extractor_side`, `compound_compressor_side`: the round dial can read as a white blob.
- `compound_extractor_front`: the flask and condenser are dark behind the smoked glass.
- `glitch`: subtle (white with sparse RGB tears), check it in game with emission.
- `mixing_table`: beaker panes are opaque frosted glass until model change 2.
- `fluid/wine_*`, `fluid/rum_mature_*`: the orange tint leaves wine brownish and dark rum olive.
- `wooden_vat`: three hoops in 16 px rows look busy on the large tub.

## Approved work unchanged (regression check)

The shared tools changed (`oslib.py`: palette scopes and `lock_rgb`, `extract_palette.py`: the
`batch3` colours, `mcrender.py`: more vanilla parents, `build_sprites.py`: `--batch 3`,
`contact_sheet.py`: `batch-3`). Check, run on 2026-12-03 in a scratch copy:

1. Two local clones of the repository were made at `HEAD` (`8cab97ec`), with `remaster`
   (`c2a0b3f3`), `origin/1.16.5` and `origin/1.12.2` set as in this worktree.
2. The working-tree `art/` was copied over `art/` in the second clone.
3. In each, `extract_palette.py`, `build_sprites.py` (batch 1), `build_sprites.py --batch 2` and
   `dr_fleur.py` were run.
4. All outputs were compared byte for byte, with each other and with the committed files.

Result: between the old and the new tools, every output is byte-identical (0 differing files
outside `art/tools`, `art/palette` and the batch-3 files). Compared with the committed files: all
95 batch-2 texture files, `batches/batch-2.json`, `batches/batch-2.md`, `batches/batch-1.json`, `batches/batch-1.md`, the Dr. Fleur outputs and
128 of the 134 batch-1 files are identical. The palette JSON produced in the scratch copy is
identical to the one in this commit.

Note: as in batch 2, six committed batch-1 files differ from what `build_sprites.py` generates
with the old and the new tools alike (`item/blotter`, `item/lsd_blotter`,
`item/orangesunshine_blotter`, `item/lsa_blotter`, `item/rolling_paper`,
`drafts/item/nbome_blotter`, owner-restored in `b4832c1c` and `dc221763`). This batch did not run
the batch-1 or batch-2 build in the repository, and `batches/batch-2.png` was not rebuilt.

## Regenerate

```sh
PY=/Volumes/SillyM.2/Projects/.venvs/orangesunshine-art/bin/python
$PY -I art/tools/extract_palette.py                      # palette incl. the batch3 ramps
$PY -I art/tools/build_sprites.py --batch 3              # batch-3 textures, this table, batch-3.json
$PY -I art/tools/contact_sheet.py batch-3                # art/batches/batch-3.png
$PY -I art/tools/build_sprites.py --batch 3 --preview /tmp/p.png juniper_log fridge_front
```

`build_sprites.py --batch 3` asserts the original size and frame count, fully opaque `opaque`
textures, alpha 0 or 255 for `cutout` textures, and the palette lock (batch-1 colours, block
stone greys and the `batch3` scope). `translucent` textures keep their alpha.

## Sprites

<!-- sprites:start -->
| File | Id | Source | Round | What changed | Status |
|---|---|---|---|---|---|
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_log.png` | `juniper_log` | refined original | 3 | Juniper bark: long narrow fibrous strips in reddish-brown with grey weathered ridges, dark furrows between them and a few lifted strip ends (the shaggy, peeling bark of Juniperus). Tiles in both directions (log side and juniper_wood). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_log_top.png` | `juniper_log (top)` | refined original | 3 | Log end: the 4-lobed fluted juniper trunk of the original, dark shaggy bark in the corner notches, a thin cream sapwood band, pink-red heartwood with growth rings and a dark pith. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/stripped_juniper_log.png` | `stripped_juniper_log` | refined original | 3 | Peeled juniper wood: was flat dark brown, now the real colour of stripped juniper (red-cedar heartwood with cream sapwood streaks), fluted along a slightly twisting grain. Also the stripped wood block and the hanging-sign particle. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/stripped_juniper_log_top.png` | `stripped_juniper_log (top)` | refined original | 3 | End grain without bark: the same lobed section, the corner notches now show the peeled surface, cream sapwood band, heartwood rings, pith. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/pale_stripped_juniper_log_top.png` | `stripped_juniper_log (unused)` | refined original | 3 | Not referenced by any model. Kept as the paler, seasoned variant of the stripped end grain: faded heartwood, radial drying checks. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_planks.png` | `juniper_planks` | refined original | 3 | Red-cedar planks (juniper heartwood is pink-red): the original salmon colour kept, vanilla four-board layout with dark seams, staggered butt joints, long grain, one cream sapwood streak and a small knot. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_leaves.png` | `juniper_leaves` | refined original | 3 | Juniper foliage: dense sprays of tiny blue-green scale leaves (was plain dark green), lit top-left, small cutout gaps like vanilla leaves. Full colour: the leaves model has tintindex 0, but no block colour provider is registered, so the tint is white. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fruiting_juniper_leaves.png` | `fruiting_juniper_leaves` | refined original | 3 | The same foliage with juniper 'berries' (fleshy seed cones): dark blue with a pale powdery bloom, 2x2 and single, scattered in the sprays. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_sapling.png` | `juniper_sapling` | refined original | 3 | Young juniper: the original windswept silhouette (curved reddish trunk, wide flat crown) kept, the crown redrawn as tufts of blue-green scale-leaf sprays with lit tops. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_door_top.png` | `juniper_door (top)` | refined original | 3 | Upper door half in red cedar: the original four glazing openings (cutout) and frame kept, grain along stiles and rails, lit and shadowed edges round each opening. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_door_bottom.png` | `juniper_door (bottom)` | refined original | 3 | Lower door half: solid red-cedar frame and a raised centre panel (bevelled, lit top-left), the original centre square kept as the panel, a small black iron latch. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/juniper_trapdoor.png` | `juniper_trapdoor` | refined original | 3 | Red-cedar trapdoor: the original 2x2 openings (cutout) with rounded corners kept, frame and centre cross with grain, lit and shadowed edges. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/entity/boat/juniper.png` | `juniper_boat` | refined original | 3 | Juniper boat on the vanilla boat layout: hull boards in red cedar along each face (lit leading edge, dark seam, grain, staggered butt joints), plank end grain on the thin faces, pale sapwood paddle handles with cedar blades. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/entity/chest_boat/juniper.png` | `juniper_chest_boat` | refined original | 3 | Juniper boat on the vanilla boat layout: hull boards in red cedar along each face (lit leading edge, dark seam, grain, staggered butt joints), plank end grain on the thin faces, pale sapwood paddle handles with cedar blades. The chest stays a normal oak chest (as on every vanilla chest boat): oak boards, dark interior, iron latch. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/entity/signs/juniper.png` | `juniper_sign` | refined original | 3 | Sign board in red-cedar planks (three boards, vanilla sign layout), the post in juniper bark. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/entity/signs/hanging/juniper.png` | `juniper_hanging_sign` | refined original | 3 | Hanging sign in stripped juniper (vanilla hanging signs use the stripped log): board and top beam with fluted reddish grain and cream sapwood streaks, dark chain holes, iron chains (shapes of the original kept). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/drying_table_top.png` | `drying_table (top)` | refined original | 3 | Herb drying table top: a dark oak frame round four oak slats with open gaps between them, so air reaches what dries on it (the original oak planks and dark beams kept as the frame). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/drying_table_side.png` | `drying_table (side)` | refined original | 3 | Side and front: slat ends of the top, an oak apron rail, corner legs, a low stretcher, and in the open frame three bundles of herbs tied up to dry (was a plain plank panel). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/drying_table_bottom.png` | `drying_table (bottom)` | refined original | 3 | Underside: oak boards with two battens and the end grain of the four legs in the corners. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/drying_table.png` | `drying_table (unused)` | refined original | 3 | Not referenced by any model (the model uses _top, _side, _bottom). Kept as a lower side view with the original transparent top four rows: the side design from row 4 down. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/iron_drying_table.png` | `iron_drying_table (side)` | refined original | 3 | Galvanised steel version (side): angle-steel legs and rails with rivets, the oak slat ends of the drying surface under the top rail, and a louvred steel panel (the original white sheet and louvres kept). Note: the model's front still uses drying_table_side, see model changes. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/iron_drying_table_top.png` | `iron_drying_table (top)` | refined original | 3 | Top: the same open oak slats, now held in a galvanised steel frame with a rivet at each corner. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/iron_drying_table_bottom.png` | `iron_drying_table (bottom)` | refined original | 3 | Underside: galvanised steel sheet with pressed louvre slots and the four angle-steel leg ends. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fridge_front.png` | `fridge (front)` | refined original | 3 | Lab fridge door: white enamel with a soft sheen, the door gap round the edge, the long dark handle of the original on the right, a small digital thermometer display, and a dark kick plate with vent slots. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fridge_side.png` | `fridge (side)` | refined original | 3 | Fridge side: white enamel panel with a soft sheen, lit top-left edges and the dark plinth that runs round the base. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fridge_top.png` | `fridge (top)` | refined original | 3 | Fridge top: white enamel with the condenser vent grille along the back edge. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fridge_bottom.png` | `fridge (bottom)` | refined original | 3 | Fridge underside: dark steel base plate (the original grey kept darker), compressor vent grille and four rubber feet. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_extractor_side.png` | `compound_extractor (side)` | refined original | 3 | Violet enamel steel cabinet (the original neon frame and dark violet panel kept): screws, louvred vents and a round temperature dial whose ticks echo the original's rays. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_extractor_top.png` | `compound_extractor (top)` | refined original | 3 | Top: the original centred star as an exhaust fan grille (chrome rim, spokes, dark blades, violet hub) in the violet cabinet frame. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_extractor_bottom.png` | `compound_extractor (bottom)` | refined original | 3 | Underside: the same fan grille as the top (air intake), as in the original. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_extractor_front.png` | `compound_extractor (front)` | refined original | 3 | Front: an inspection window in the violet cabinet. Behind smoked glass the original layout now reads as real glassware: a horizontal glass condenser in clamps (the dark bar) over a round-bottom flask with amber extract sitting in a black heating mantle (the dark dome). Off state. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/extractor_front_on.png` | `compound_extractor (front, on (unused))` | refined original | 3 | Not referenced by any model or blockstate (no lit state yet). The running extractor: the mantle glows red-orange, the extract boils bright yellow and yellow-green distillate runs through the condenser (the original's rainbow liquid and flame, toned to real colours), red power lamp. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_compressor_side.png` | `compound_compressor (side)` | refined original | 3 | Same violet cabinet as the extractor, the dial is a pressure gauge with a red zone. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_compressor_top.png` | `compound_compressor (top)` | refined original | 3 | Top: fan grille in the violet cabinet frame (shared design with the extractor, as in the original). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_compressor_bottom.png` | `compound_compressor (bottom)` | refined original | 3 | Underside: fan grille, as the top. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/compound_compressor_front.png` | `compound_compressor (front)` | refined original | 3 | Front: inspection window showing a pellet press. The original dark bar is the steel crossbeam with bolt heads, a chrome piston rod drives the platen down onto the dark round die block (the original dome) with a white pellet in it. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/glitch.png` | `glitch` | refined original | 3 | Glitch block (set by a reality rift, emissive): the original pure white kept as the base, torn by horizontal scanline slices with red / cyan colour fringes and a few dead black pixels, so it reads as a rendering error in the world. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/lattice.png` | `lattice` | refined original | 3 | Garden trellis: the original diagonal lattice and its openings kept, now as crossed wooden laths. The laths running up to the right lie on top (lit), the others pass under them (shadowed where they cross). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/rift_jar.png` | `rift_jar (unused)` | refined original | 3 | Not referenced by a model (the block renders the rift_jar entity model, the item uses the vanilla glass bottle). Kept as a jar sprite in the original layout: cork lid, clear glass with a highlight, a band of dark red rift fluid and a gold wax seal. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/mortar_pestle.png` | `mortar_pestle` | refined original | 3 | Grey granite mortar and pestle (the model maps everything to the top-left 6x6 pixels): speckled stone, polished lighter rim row, the original grey kept. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/burner_base_top.png` | `bunsen_burner` | refined original | 3 | Gas burner plate: black cast iron with the original concentric rings as a brass burner crown (a ring of dark flame ports round a centre cap), lit rim and side edges. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/burner_leg.png` | `bunsen_burner` | refined original | 3 | Burner legs (the model uses the top-left 4x3 pixels): black cast iron, lit front edge. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/distillery.png` | `distillery` | refined original | 3 | Copper pot still. Hammered copper with lit and shadowed seams and rivet rows on the big panels, sight glasses in polished brass bezels: the clear panes of the original are now pale glass (partial alpha, the block renders TRANSLUCENT) with a glare streak and the original white specks as condensation drops, the boiler glasses show a level of amber wash. Soot on the base plate over the fire, the domed lid with its vapour outlet, the condenser arm as a soldered copper pipe. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/flask.png` | `flask` | refined original | 3 | Copper receiver flask, same build as the distillery. Hammered copper with lit and shadowed seams and rivet rows on the big panels, sight glasses in polished brass bezels: the clear panes of the original are now pale glass (partial alpha, the block renders TRANSLUCENT) with a glare streak and the original white specks as condensation drops, the lower glasses show the collected amber distillate. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/mixing_table.png` | `mixing_table` | refined original | 3 | Lab magnetic stirrer hotplate: blue enamel body and sloped control panel (the original blue kept) with a small red temperature display, black knobs with white pointers (were teal), red and green pilot lamps, an aluminium-rimmed white ceramic hot plate, and the octagonal glass beaker: white rim, pale glass edges, a glass base with a white PTFE stir bar. The beaker panes were alpha 0, they are now pale glass at alpha 64: opaque frosted glass in the current SOLID layer, tinted see-through glass if the block moves to TRANSLUCENT (see model changes). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/wooden_vat.png` | `wooden_vat` | refined original | 3 | Oak mash tub: vertical staves with dark seams and grain, three iron hoops at the original rows (the separate ring elements use the top hoop rows), a darker damp inside with a mash stain line, a board floor, and the stave tops as end grain round the open rim. The unused top-left block copies the floor. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/bottle_rack.png` | `bottle_rack` | refined original | 3 | Dark-stained oak wine rack: side walls of vertical boards with grain and lit front edges, shelves as boards running along the rack with a dark groove that cradles the bottles. The unused lavender patch of the original is kept (it becomes opaque in the palette lock). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tray.png` | `tray` | refined original | 3 | Dark steel drying tray: a perforated sheet (a grid of dark holes) with a soft sheen, lit rolled edges and steel handles (the original dark grey kept). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/beer_still.png` | `fluid_beer (still)` | refined original | 3 | Lager: soft ripples with carbonation bubbles rising. Neutral grey texture, the runtime tint #feaa08 gives the colour, about #e0a020. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/beer_flow.png` | `fluid_beer (flow)` | refined original | 3 | Lager: soft ripples with carbonation bubbles rising. Neutral grey texture, the runtime tint #feaa08 gives the colour, about #e0a020. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/cider_still.png` | `fluid_cider (still)` | refined original | 3 | Sparkling cider: lighter, finer bubbles. Neutral grey texture, the runtime tint #edc13b gives the colour, about #e8c060. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/cider_flow.png` | `fluid_cider (flow)` | refined original | 3 | Sparkling cider: lighter, finer bubbles. Neutral grey texture, the runtime tint #edc13b gives the colour, about #e8c060. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/clear_still.png` | `fluid_clear (still)` | refined original | 3 | Clear spirit: faint ripples only, nearly invisible (alpha kept). Neutral grey texture, the runtime tint #ffffff gives the colour, about #e6eef0. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/clear_flow.png` | `fluid_clear (flow)` | refined original | 3 | Clear spirit: faint ripples only, nearly invisible (alpha kept). Neutral grey texture, the runtime tint #ffffff gives the colour, about #e6eef0. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/coffee_still.png` | `fluid_coffee (still)` | refined original | 3 | Black coffee: dark, slow swirl with a lit sheen. Neutral grey texture, the runtime tint #a77d55 gives the colour, about #4a2c18. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/coffee_flow.png` | `fluid_coffee (flow)` | refined original | 3 | Black coffee: dark, slow swirl with a lit sheen. Neutral grey texture, the runtime tint #a77d55 gives the colour, about #4a2c18. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/ketchup_still.png` | `fluid_ketchup (still)` | refined original | 3 | Ketchup: opaque, very slow broad folds. Red-corrected texture (the code tints it orange #ffaa08), texture x tint = #a8180e. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/ketchup_flow.png` | `fluid_ketchup (flow)` | refined original | 3 | Ketchup: opaque, very slow broad folds. Red-corrected texture (the code tints it orange #ffaa08), texture x tint = #a8180e. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/mead_still.png` | `fluid_mead (still)` | refined original | 3 | Mead: honey-gold, slow ripples with glints. Neutral grey texture, the runtime tint #e9ae3b gives the colour, about #d89a2a. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/mead_flow.png` | `fluid_mead (flow)` | refined original | 3 | Mead: honey-gold, slow ripples with glints. Neutral grey texture, the runtime tint #e9ae3b gives the colour, about #d89a2a. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/rice_wine_still.png` | `fluid_rice_wine (still)` | refined original | 3 | Sake / rice wine: cloudy, drifting milky swirls. Neutral grey texture, the runtime tint #cac4b2 gives the colour, about #cac4b2. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/rice_wine_flow.png` | `fluid_rice_wine (flow)` | refined original | 3 | Sake / rice wine: cloudy, drifting milky swirls. Neutral grey texture, the runtime tint #cac4b2 gives the colour, about #cac4b2. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/rum_mature_still.png` | `fluid_rum_mature (still)` | refined original | 3 | Dark aged rum: deep amber-brown, ripples with glints. Neutral grey texture, the runtime tint #feaa08 gives the colour, about #8a4a14. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/rum_mature_flow.png` | `fluid_rum_mature (flow)` | refined original | 3 | Dark aged rum: deep amber-brown, ripples with glints. Neutral grey texture, the runtime tint #feaa08 gives the colour, about #8a4a14. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/rum_semi_mature_still.png` | `fluid_rum_semi_mature (still)` | refined original | 3 | Young rum: lighter amber, ripples. Neutral grey texture, the runtime tint #feaa08 gives the colour, about #c8862e. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/rum_semi_mature_flow.png` | `fluid_rum_semi_mature (flow)` | refined original | 3 | Young rum: lighter amber, ripples. Neutral grey texture, the runtime tint #feaa08 gives the colour, about #c8862e. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/slurry_still.png` | `fluid_slurry (still)` | refined original | 3 | Mash slurry: thick, slow, with drifting grain sediment. Neutral grey texture, the runtime tint #704e21 gives the colour, about #6e4c22. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/slurry_flow.png` | `fluid_slurry (flow)` | refined original | 3 | Mash slurry: thick, slow, with drifting grain sediment. Neutral grey texture, the runtime tint #704e21 gives the colour, about #6e4c22. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/tea_still.png` | `fluid_tea (still)` | refined original | 3 | Green tea: clear, gentle ripples. Neutral grey texture, the runtime tint #9bab62 gives the colour, about #9ba050. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/tea_flow.png` | `fluid_tea (flow)` | refined original | 3 | Green tea: clear, gentle ripples. Neutral grey texture, the runtime tint #9bab62 gives the colour, about #9ba050. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/tomato_juice_still.png` | `fluid_tomato_juice (still)` | refined original | 3 | Tomato juice: slow ripples with drifting pulp. Red-corrected texture (the code tints it orange #ffaa08), texture x tint = #b8281c. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/tomato_juice_flow.png` | `fluid_tomato_juice (flow)` | refined original | 3 | Tomato juice: slow ripples with drifting pulp. Red-corrected texture (the code tints it orange #ffaa08), texture x tint = #b8281c. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/wine_still.png` | `fluid_wine (still)` | refined original | 3 | Red wine: deep red, ripples with glints. Red-corrected texture (the code tints it orange #feaa08), texture x tint = #5a0f1c. Alpha kept from the original. 32 frames loop seamlessly (period 16 px, 32 frames), as vanilla water_still. | draft, awaiting owner review (batch 3) |
| `common/src/main/resources/assets/orangesunshine/textures/block/fluid/wine_flow.png` | `fluid_wine (flow)` | refined original | 3 | Red wine: deep red, ripples with glints. Red-corrected texture (the code tints it orange #feaa08), texture x tint = #5a0f1c. Alpha kept from the original. Flow: the same material in vertical streaks scrolling down 1 px per frame (32 frames loop). Not used at runtime (getFlowTexture returns the still texture). | draft, awaiting owner review (batch 3) |
<!-- sprites:end -->
