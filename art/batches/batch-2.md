# Art batch 2: crops, plants and ores

Status: **draft, awaiting owner review** (branch `remaster-art`, not merged).
Date: 2026-12-03
Direction: spec section 13, "16x true-to-life". Every growth stage of the batch-2 plants should
read as the real plant (leaf shape, flower colour, growth habit) at 16x16 in its cross or crop
model. Stages visibly progress. Ores use a vanilla-like stone base with flecks true to the
mineral. Texture-only change: file names, sizes and the stage counts the models and blockstates
use are unchanged. No model or blockstate was edited.

## What to look at

| What | File |
|---|---|
| Contact sheet: per family, every stage in a row. Per stage: original (4x, 1x), new (8x, 1x) and a mock in-game render of the block model | `art/batches/batch-2.png` |
| Manifest for the tools | `art/batches/batch-2.json` |
| Drawing code (one function per texture or stage set) | `art/tools/blocks.py` |
| Mock renderer for block models | `art/tools/mcrender.py` |

Counts: 91 sprites for 24 block ids, written to 95 texture files (`weed_stage0-3` is also written
to the unused duplicate `cannabis_stage0-3`). 22 family cards on the sheet.

Families: cannabis (weed), coca, tobacco (+ top), coffea (+ top), hop, jimsonweed, belladonna,
tomatoes, kratom, salvia, peyote, San Pedro, morning glory (+ runner, lattice), wine grape
lattice, agave (fan, flower, leaves), ayahuasca, brown and red mushrooms, cut poppy, and the ores
sulfur_ore, phosphorus_ore, pyrolusite, salt_deposit, psych_ore.

Out of scope, unchanged: juniper wood set, machines, fluids, GUIs, entities (also the peyote
block-entity textures in `textures/entity/peyote/`).

The mocks are approximate: orthographic, no ambient occlusion, no biome tint, no random offset.
Cross models are seen along a block axis, crop and custom models from the block diagonal. The
lattice mocks ignore `uvlock`. San Pedro is shown with its own `san_pedro_plant_stage*` models
(see model change 1). Two-block plants show the top texture on a grown bottom block.

## Model changes requested

Not made (texture-only batch). Each one is needed only for the art to read as drawn.

1. **San Pedro blockstate** (`blockstates/san_pedro_plant.json`) maps every age to the
   `peyote_plant_stage*` models. Point it at the existing `san_pedro_plant_stage0-3` models so
   the new column textures show. Stage 0 is a full, vertically tileable segment for the lower
   blocks of a stack, stages 1-3 are the growing tip. Optional: a narrower column model with side
   and top faces would read more like a cactus than the cross.
2. **Peyote double draw.** The blockstate uses the `peyote_plant_stage*` cross models and
   `PeyoteBlockEntityRenderer` also draws the entity model (`textures/entity/peyote/`). Use the
   particle-only `block/peyote` model in the blockstate, or drop the renderer, so only one plant
   shows.
3. **Coffea bottom block.** The blockstate maps ages 0-7 to `coffea_stage0-3` (two ages per
   texture). The textures `coffea_stage4-7` (flowers, green, ripening and red cherries) exist and
   are drawn. Map age N to `coffea_stageN` to show them.
4. **Belladonna and tomatoes early stages** reuse `jimsonweed_stage0-6` and `jimsonweed_stage0-4`.
   That is fine for seedlings. Own early textures are possible if the owner wants them.
5. **Render layer (code, not a model).** `PSRenderers.blockRenderLayers()` does not list
   `PEYOTE`, `SAN_PEDRO_BLOCK`, `CUT_POPPY_BLOCK` or `AYAHUASCA_BLOCK` as `CUTOUT`. Their
   textures are cutout (alpha 0 or 255). Without the cutout layer the transparent pixels can
   render opaque. `brown_shrooms` and `red_shrooms` have blockstates and models but no
   registered block on this branch. A block added for them also needs `CUTOUT`.
6. **Optional ore model.** A two-layer ore model (vanilla `block/stone` plus an overlay) would
   match neighbouring stone exactly. The textures here use an own stone pattern in the four
   vanilla stone greys, so they also work as plain `cube_all`.
7. **San Pedro plant item** (`items/san_pedro_plant.json`) shows the `san_pedro_plant_stage0`
   cross block model in the inventory, which is now a plain segment. A 2D item or a stage-3 model
   would read better.

## Decisions to confirm

- **Stone base.** Own noise pattern quantised to the four vanilla stone greys (`#686868`,
  `#747474`, `#7f7f7f`, `#8f8f8f`), not a copy of vanilla `stone.png`. Ore flecks use socket
  shading: darker pixel below-right, lighter above-left.
- **Ores.** sulfur: yellow crystal clusters. phosphorus: pale greenish-white nodules.
  pyrolusite: black-grey metallic lumps with dendrite streaks and blue-grey glints. salt: pale
  pinkish-white halite cubes. psych_ore: the original fleck layout kept, recoloured to the
  palette magenta and violet with a pink glint (fictional, identity kept).
- **Peyote, San Pedro, cut poppy** were a single image repeated for all stages. They now
  progress (button sizes and pup and flower, column height and flower, bloom > pod > scored pod
  with white latex > dried brown latex).
- **Tobacco flowers are pink** (Nicotiana tabacum). **Wine grapes ripen blue-black.**
- **agave_flower and agave_leaves** are not referenced by any model or blockstate. They are
  redrawn with the old layout (flower uses the old alpha mask), so UV use stays compatible.
- **Coffea stages 4-7** are drawn for model change 3. Until then they are unused.

## Sprites I am unsure about

- `weed_stage0-2`: fan leaves are small at 1x. Stage 3 reads well.
- `hop_stage1-2`: the lobed leaves can read as blobs at 1x.
- `kratom_stage2-3`: the red midribs (red-veined kratom) read as stripes across the leaves.
- `brown_shrooms`: flat caps, may read as a generic mushroom.
- `agave_fan`: the custom model squeezes the leaf halves, check it in game.
- `ayahuasca_stage0`: the small base of the liana is hard to read.
- `jimsonweed_stage1-3`: redrawn late (alternate single leaves on long petioles).
- `san_pedro_plant_stage0`: correct only after model change 1.

## Approved work unchanged (regression check)

The shared tools changed (`oslib.py`: block palette scope and the `raster` renderer moved out of
`dr_fleur.py`, `extract_palette.py`: 4 block-scoped stone greys, `build_sprites.py`: `--batch 2`).
Check, run on 2026-12-03 in a scratch copy:

1. `art/` of `HEAD` (`dc221763`) and `art/` of the working tree were copied to two scratch
   folders.
2. In each, `extract_palette.py`, `build_sprites.py` (batch 1) and `dr_fleur.py` were run.
3. All outputs were compared byte for byte.

Result: all 134 batch-1 texture and draft files, `batches/batch-1.json`, `batches/batch-1.md` and
the Dr. Fleur outputs (`dr_fleur.png`, `.bbmodel`, `_preview.png`, `_uv.json`) are
byte-identical between the old and the new tools. The Dr. Fleur outputs are also identical to the
committed files. The palette JSON only gains 4 colours with `"scope": "block"` and a
`block_ramps` key. The first 126 colours are unchanged, and the default `Palette()` used by
batch 1 still loads only those 126.

Note: six committed batch-1 files differ from what `build_sprites.py` generates with the old and
the new tools alike: `item/blotter`, `item/lsd_blotter`, `item/orangesunshine_blotter`,
`item/lsa_blotter`, `item/rolling_paper` and `drafts/item/nbome_blotter`. The owner restored them
from older commits (`b4832c1c`, `dc221763`). This batch did not run the batch-1 build in the
repository, and these files are untouched. A plain batch-1 build would overwrite them.

## Regenerate

```sh
PY=/Volumes/SillyM.2/Projects/.venvs/orangesunshine-art/bin/python
$PY -I art/tools/build_sprites.py --batch 2              # block textures, this table, batch-2.json
$PY -I art/tools/contact_sheet.py batch-2                # art/batches/batch-2.png
$PY -I art/tools/build_sprites.py --batch 2 --preview /tmp/p.png coca_stage3 sulfur_ore
```

`build_sprites.py --batch 2` asserts 16x16, alpha 0 or 255 only, opaque ores, and the palette
lock (batch-1 colours plus the block-scoped stone greys).

## Sprites

<!-- sprites:start -->
| File | Id | Source | Round | What changed | Status |
|---|---|---|---|---|---|
| `common/src/main/resources/assets/orangesunshine/textures/block/weed_stage0.png`<br>`common/src/main/resources/assets/orangesunshine/textures/block/cannabis_stage0.png` | `cannabis (stage 0)` | refined original | 2 | Seedling: two round cotyledons and the first pair of single serrated true leaves on a short stem. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/weed_stage1.png`<br>`common/src/main/resources/assets/orangesunshine/textures/block/cannabis_stage1.png` | `cannabis (stage 1)` | refined original | 2 | Young plant: stem with two nodes of 5-leaflet fan leaves (serrated, narrow leaflets), lit from the top-left. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/weed_stage2.png`<br>`common/src/main/resources/assets/orangesunshine/textures/block/cannabis_stage2.png` | `cannabis (stage 2)` | refined original | 2 | Vegetative bush: the wide OS silhouette kept, now built from real 7-leaflet fan leaves around a central stalk. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/weed_stage3.png`<br>`common/src/main/resources/assets/orangesunshine/textures/block/cannabis_stage3.png` | `cannabis (stage 3)` | refined original | 2 | Flowering: full-height plant, frosty light-green colas at the top and side branches with orange and white pistils. Stalk leaves the top edge so stacked blocks connect. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coca_stage0.png` | `coca (stage 0)` | refined original | 2 | Seedlings in the row: short reddish twigs with pairs of small oval coca leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coca_stage1.png` | `coca (stage 1)` | refined original | 2 | Young shrubs: straight reddish-brown twigs, alternate oval leaves, lighter undersides. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coca_stage2.png` | `coca (stage 2)` | refined original | 2 | Bushy shrub: dense oval leaves on straight branches (the OS bushy block kept). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coca_stage3.png` | `coca (stage 3)` | refined original | 2 | Mature shrub with clusters of glossy red drupes along the branches, the OS red dots kept. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_stage0.png` | `tobacco (stage 0)` | refined original | 2 | Seedling rosette: a few broad Nicotiana leaves flat on the ground. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_stage1.png` | `tobacco (stage 1)` | refined original | 2 | Young plant: broad pale-ribbed leaves spreading from a short stem. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_stage2.png` | `tobacco (stage 2)` | refined original | 2 | Large plant: huge drooping leaves, alternate, sessile, pale midribs. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_stage3.png` | `tobacco (stage 3)` | refined original | 2 | Full bottom block: thick stalk to the top edge, the biggest leaves low and drooping (the top block grows from here). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_top_stage0.png` | `tobacco (top stage 0)` | refined original | 2 | Top block: stalk with smaller upper leaves narrowing to the tip. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_top_stage1.png` | `tobacco (top stage 1)` | refined original | 2 | Top block: the flower panicle forms, green buds on branching stems. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_top_stage2.png` | `tobacco (top stage 2)` | refined original | 2 | Top block: pink trumpet flowers open on the panicle (true N. tabacum pink). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tobacco_top_stage3.png` | `tobacco (top stage 3)` | refined original | 2 | Top block: pink flowers and brown seed capsules, the plant is ready. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage0.png` | `coffea (stage 0)` | redrawn | 2 | Seedling ('butterfly' stage): short woody stem with two round cotyledons. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage1.png` | `coffea (stage 1)` | redrawn | 2 | Young shrub: two pairs of glossy dark-green elliptic leaves on a woody stem. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage2.png` | `coffea (stage 2)` | redrawn | 2 | Shrub: horizontal side branches start, leaf pairs held flat, a gloss pixel on each leaf. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage3.png` | `coffea (stage 3)` | redrawn | 2 | Full bottom block: stem to the top edge, three tiers of side branches with leaf pairs. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage4.png` | `coffea (stage 4)` | redrawn | 2 | Flowering (texture present, not used by the current blockstate): white jasmine-like flower clusters at the leaf axils. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage5.png` | `coffea (stage 5)` | redrawn | 2 | Green cherries clustered along the branches (unused by the current blockstate). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage6.png` | `coffea (stage 6)` | redrawn | 2 | Cherries ripening green to yellow and red (unused by the current blockstate). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_stage7.png` | `coffea (stage 7)` | redrawn | 2 | Ripe red coffee cherries along every branch (unused by the current blockstate). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_top_stage0.png` | `coffea (top stage 0)` | redrawn | 2 | Top block: the leader shoot continues with small glossy leaf pairs. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_top_stage1.png` | `coffea (top stage 1)` | redrawn | 2 | Top block: full crown, white flower clusters at the axils. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_top_stage2.png` | `coffea (top stage 2)` | redrawn | 2 | Top block: green cherries along the branches. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/coffea_top_stage3.png` | `coffea (top stage 3)` | redrawn | 2 | Top block: ripe red cherries (also the potted coffea texture). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/hop_stage0.png` | `hop (stage 0)` | redrawn | 2 | Shoot: a young bine with two small heart-shaped leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/hop_stage1.png` | `hop (stage 1)` | redrawn | 2 | Climbing bine twining up, opposite 3-lobed coarse leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/hop_stage2.png` | `hop (stage 2)` | redrawn | 2 | Bine to the top edge (stacks connect), several leaf pairs, curled growing tip. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/hop_stage3.png` | `hop (stage 3)` | redrawn | 2 | Hop cones: pale yellow-green papery strobiles hanging in clusters from the leaf axils. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage0.png` | `jimsonweed (stage 0)` | redrawn | 2 | Seedling: two narrow cotyledons on a short stem (stages 0-4 are shared with belladonna and tomatoes). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage1.png` | `jimsonweed (stage 1)` | redrawn | 2 | First true leaf: ovate, dull green, on a long petiole above the cotyledons. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage2.png` | `jimsonweed (stage 2)` | redrawn | 2 | Young plant: alternate ovate leaves spreading from a pale green stem. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage3.png` | `jimsonweed (stage 3)` | redrawn | 2 | Taller young plant: three alternate leaves and a leaf bud at the tip. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage4.png` | `jimsonweed (stage 4)` | redrawn | 2 | Bushy young plant forking at the top (last stage shared with tomatoes). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage5.png` | `jimsonweed (stage 5)` | redrawn | 2 | Datura habit: forked stems, large coarsely toothed leaves (shared with belladonna). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage6.png` | `jimsonweed (stage 6)` | redrawn | 2 | Closed green flower buds stand upright in the forks (shared with belladonna). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/jimsonweed_stage7.png` | `jimsonweed (stage 7)` | redrawn | 2 | Jimsonweed in flower: white trumpet flowers open upright in the forks, a spiny green thorn-apple capsule. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/belladonna_stage7.png` | `belladonna (stage 7)` | redrawn | 2 | Belladonna ripe: the stage-6 body with drooping dull purple-brown bell flowers and glossy black berries sitting on green star calyces. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tomatoes_stage5.png` | `tomatoes (stage 5)` | redrawn | 2 | Tomato in flower: the shared young body with yellow star flower trusses and the first small green fruits. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tomatoes_stage6.png` | `tomatoes (stage 6)` | redrawn | 2 | Green tomatoes swelling, the first ones turning orange. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/tomatoes_stage7.png` | `tomatoes (stage 7)` | redrawn | 2 | Ripe red tomatoes in clusters, a light glint on each fruit. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/kratom_stage0.png` | `kratom (stage 0)` | redrawn | 2 | Seedlings: two small Mitragyna seedlings with a pair of glossy leaves each. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/kratom_stage1.png` | `kratom (stage 1)` | redrawn | 2 | Sapling: thin woody stem, opposite ovate pointed leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/kratom_stage2.png` | `kratom (stage 2)` | redrawn | 2 | Young tree: large glossy dark leaves in opposite pairs, red midribs (red-vein kratom). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/kratom_stage3.png` | `kratom (stage 3)` | redrawn | 2 | Mature: big leaves with red veins and two yellow globular flower heads, Mitragyna's typical pom-pom flowers. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/salvia_stage0.png` | `salvia (stage 0)` | redrawn | 2 | Rooted cuttings: square green stems with one pair of soft ovate leaves each. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/salvia_stage1.png` | `salvia (stage 1)` | redrawn | 2 | Young plants: bright green, large opposite toothed leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/salvia_stage2.png` | `salvia (stage 2)` | redrawn | 2 | Bushy and sprawling: big soft leaves, pale square stems. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/salvia_stage3.png` | `salvia (stage 3)` | redrawn | 2 | In flower: an arching spike of white corollas in violet calyces (keeps the old purple). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/peyote_plant_stage0.png` | `peyote (stage 0)` | refined original | 2 | Seedling: a tiny blue-green Lophophora button at the soil line. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/peyote_plant_stage1.png` | `peyote (stage 1)` | refined original | 2 | Young button: low dome, the first wool tufts on the ribs. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/peyote_plant_stage2.png` | `peyote (stage 2)` | refined original | 2 | Mature button: ribbed blue-green dome with white wool tufts instead of spines (same look as the approved peyote item). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/peyote_plant_stage3.png` | `peyote (stage 3)` | refined original | 2 | Flowering: the pink flower opens in the woolly crown, a small pup at the side. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/san_pedro_plant_stage0.png` | `san_pedro (stage 0)` | refined original | 2 | Column segment (the look of every lower segment, tiles top to bottom): blue-green Echinopsis pachanoi stem, rib ridges and grooves, woolly areoles with short brown spines. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/san_pedro_plant_stage1.png` | `san_pedro (stage 1)` | refined original | 2 | New growth: a fresh-green growing tip rises from the segment below. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/san_pedro_plant_stage2.png` | `san_pedro (stage 2)` | refined original | 2 | The tip reaches half height, domed crown with crowded woolly areoles. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/san_pedro_plant_stage3.png` | `san_pedro (stage 3)` | refined original | 2 | Full top segment: domed crown and a large white night flower with a hairy tube. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_stage0.png` | `morning_glory (stage 0)` | redrawn | 2 | Seedling: the butterfly-shaped, deeply notched cotyledons of Ipomoea. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_stage1.png` | `morning_glory (stage 1)` | redrawn | 2 | Young vine: twining stem with heart-shaped leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_stage2.png` | `morning_glory (stage 2)` | redrawn | 2 | Climbing vine, more heart leaves, pale twisted flower buds and a curled tip. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_stage3.png` | `morning_glory (stage 3)` | redrawn | 2 | In flower: sky-blue funnel flowers with a white throat and yellow centre (Heavenly Blue). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_connection.png` | `morning_glory (connection)` | redrawn | 2 | Runner that reaches to the next lattice: rows 8-15 are the side view (stem with heart leaves and one open flower), rows 6-7 the top view, rows 0-5 only feed the particles (two leaves and a flower). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_lattice_0.png` | `morning_glory (stage 0)` | redrawn | 2 | Lattice, just planted: one twining stem per face with a few small heart leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_lattice_1.png` | `morning_glory (stage 1)` | redrawn | 2 | More heart leaves climbing the lattice. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_lattice_2.png` | `morning_glory (stage 2)` | redrawn | 2 | Dense leaf cover, the lattice still shows through. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/morning_glory_lattice_3.png` | `morning_glory (stage 3)` | redrawn | 2 | Dense cover with sky-blue flowers (white throat, yellow centre). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/wine_grape_lattice_0.png` | `wine_grapes (stage 0)` | redrawn | 2 | Dormant vine: woody brown canes on the lattice with swelling buds. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/wine_grape_lattice_1.png` | `wine_grapes (stage 1)` | redrawn | 2 | Bud break: young bronze-green leaves and the first tendrils. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/wine_grape_lattice_2.png` | `wine_grapes (stage 2)` | redrawn | 2 | Full canopy: 5-lobed grape leaves, small green grape bunches. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/wine_grape_lattice_3.png` | `wine_grapes (stage 3)` | redrawn | 2 | Harvest: dark blue-black wine grapes with a pale bloom, hanging in bunches. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/agave_fan.png` | `agave` | redrawn | 2 | Blue agave leaf for the agave model: the top half (rows 0-7) is one leaf with its spine at row 0, the bottom half the same leaf upside down (the model shows it rotated 180 degrees). Glaucous blue-green, pale keel, darker rim with small brown marginal teeth, dark terminal spine. The model squeezes 16 px into 5 units, so the broad base reads as a long pointed leaf. Rows 5-10, columns 5-10 (the core cube) are solid leaf base. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/agave_flower.png` | `agave (unused)` | redrawn | 2 | Not referenced by any current model. Kept UV-compatible with the old file (same opaque regions): columns 0-5 are the green flower stalk (asparagus-like spike with bract scales), the top-right block the yellow flower clusters. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/agave_leaves.png` | `agave (unused)` | redrawn | 2 | Not referenced by any current model. Full-square agave leaf surface for a leaves/cube use: glaucous blue-green with long fibre streaks, now fully opaque (the old file had 26 half-transparent pixels). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/ayahuasca_stage0.png` | `ayahuasca (stage 0)` | refined original | 2 | Sprout: a short twisted woody liana (Banisteriopsis caapi) with two pairs of opposite leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/ayahuasca_stage1.png` | `ayahuasca (stage 1)` | refined original | 2 | Young liana: the twisted stems arch outwards, opposite ovate pointed leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/ayahuasca_stage2.png` | `ayahuasca (stage 2)` | refined original | 2 | Spreading vine mass, low and wide like the OS original, now opaque leaves (binary alpha). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/ayahuasca_stage3.png` | `ayahuasca (stage 3)` | refined original | 2 | Flowering: small pale pink flower clusters among the leaves. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/brown_shrooms.png` | `brown_shrooms` | refined original | 2 | Was a single orange cap. Now a cluster of three Psilocybe cubensis on the ground: caramel caps with a darker centre, dark gills, white stems with blue bruising at the base (matches the approved brown_shrooms item). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/red_shrooms.png` | `red_shrooms` | refined original | 2 | Same red cap, now a true Amanita muscaria: domed scarlet cap with white warts, white stem with a skirt-like ring and bulb base, plus a young egg-shaped button beside it (matches the approved red_shrooms item). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/cut_poppy_stage0.png` | `cut_poppy (stage 0)` | refined original | 2 | In bloom: scarlet Papaver cup with a dark basal blotch, glaucous grey-green clasping leaves (the OS red poppy kept). | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/cut_poppy_stage1.png` | `cut_poppy (stage 1)` | refined original | 2 | Petals falling: two loose red petals, the blue-green seed pod with its crown shows. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/cut_poppy_stage2.png` | `cut_poppy (stage 2)` | refined original | 2 | Cut: the pod is scored top to bottom and white latex beads up on the cuts. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/cut_poppy_stage3.png` | `cut_poppy (stage 3)` | refined original | 2 | Ready: the latex has dried to brown streaks on the pod, ready to collect with a bottle. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/sulfur_ore.png` | `sulfur_ore` | redrawn | 2 | Vanilla-style ore on the own stone base: native sulfur as bright lemon-yellow crystal clusters with hard facets (pale glint top-left, olive-brown shadow facet), darker stone socket below each cluster. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/phosphorus_ore.png` | `phosphorus_ore` | redrawn | 2 | Phosphate rock: pale greenish-cream rounded phosphorite nodules (apatite green tint), a white glint on each, grey-green shadow side, in the own stone base. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/pyrolusite.png` | `pyrolusite` | redrawn | 2 | Pyrolusite (manganese dioxide): sooty black-grey radiating masses with steel-grey metallic glints, and the typical black dendrites branching through the stone. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/salt_deposit.png` | `salt_deposit` | redrawn | 2 | Rock salt: pale pinkish-white halite cubes (square faces, lit top-left edge, rosy shadow edge), a few intergrown, set in the own stone base. | draft, awaiting owner review (batch 2) |
| `common/src/main/resources/assets/orangesunshine/textures/block/psych_ore.png` | `psych_ore` | refined original | 2 | Same fictional mineral and the same fleck layout as the OS original, now on the own stone base: magenta flecks lit, violet flecks shaded, a pink glint on the top-left fleck of each group and a deep-violet socket under it. | draft, awaiting owner review (batch 2) |
<!-- sprites:end -->
