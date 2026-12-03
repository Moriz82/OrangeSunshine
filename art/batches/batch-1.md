# Art batch 1: item sprites, palette, Dr. Fleur

Status: **awaiting owner review** (branch `remaster-art`, not merged)
Date: 2026-12-03
Direction: spec section 13, "16x true-to-life". 16x16 items, light from the top-left,
every colour locked to the Orange Sunshine palette, PsychonautWiki-only realism.

## What to look at

| What | File |
|---|---|
| Contact sheet (8x and 1x, before / after) | `art/contact-sheets/batch-1.png` |
| Palette swatch and data | `art/palette/os_palette.png`, `art/palette/os_palette.json` |
| Dr. Fleur model (Blockbench, texture embedded) | `art/models/dr_fleur.bbmodel` |
| Dr. Fleur texture (64x64) | `art/models/dr_fleur.png` |
| Dr. Fleur renders (front, side, 3/4, back) | `art/models/dr_fleur_preview.png` |
| Dr. Fleur UV map (face rects, blink frame) | `art/models/dr_fleur_uv.json` |

Counts: 42 existing ids refined or redrawn (46 sprite files with the lit / filled variants,
written to 54 texture files), 25 new ids drafted in `art/drafts/item/`.

## Palette

126 colours: 122 taken from 277 original textures (1.16.5 `item` + `block`, 1.12.2 `items` +
`blocks`), 4 documented extensions for real products the originals never had
(2C-B pink x2, prescription blue, Dr. Fleur shirt blue). Excluded: the 1.12.2 `mod/` folder
(ported Psychedelicraft art), GUIs, entity skins, and the photo-like `cake_bar` and `codeine`.

## Decisions to confirm

- **Ids renamed on 1.21.11.** Where the 1.21.11 model points at a Psychedelicraft name
  (`cannabis_buds`, `cannabis_leaf`, `cannabis_seeds`, `dried_cannabis_*`, `coca_leaves`,
  `brown_magic_mushrooms`, `red_magic_mushrooms`), the sprite is written to that file AND to the
  orphan Orange Sunshine file (`weed_bud`, `weed_leaf`, ...). Plan 3 can pick either id.
- **Model change.** `models/item/ald52.json` and `models/item/lsd25.json` used the tinted compound
  vial and ignored the OS bottles. They now use `item/generated` with `orangesunshine_bottle` and
  `lsd_bottle`, so the refined bottles show up.
- **Realism over the old colours:** opium is dark red-brown (was purple-grey), the LSD liquid is a
  faint violet (was neon magenta, real solution is near clear), corks are tan, cured tobacco is
  golden, coca seeds are the red drupes coca is sown from.
- **Blotters** keep the OS diamond silhouette but are a 45-degree sheet instead of the flat 2:1
  one, so tabs and print read at 1x.
- **Brands removed:** no "CAKE" or "999 JUICE" text on `cake_bar` and `codeine`.
- **Provisional ids for the new items:** `psych_dust`, `sunshine_spirit`, `rift_salt`,
  `glassmelt_base`, `shard_slurry`, `crystal_meth`, `void_paste`, `fentanyl_powder`, `angel_wash`,
  `wet_joint`, `angel_dust`, `bitter_ink`, `nbome_blotter` (25B Blotter), `fizz_grit`,
  `flakka_gravel`, `shade_oil`, `black_tar`, `rose_dust`, `two_cb_pills`, `pill_binder`,
  `oxycodone`, `perc_30`, `valium`, `xanax`, `steroids`.

## Known weak sprites

- `rolling_paper`: the booklet reads as a small box.
- `shard_slurry`: the crystallising dish reads as a pie dish.
- `void_paste`: the jar reads as a dark square at 1x.
- `rig`: the mini rig is close to a lab retort.
- `wet_joint`, `fentanyl_powder`: correct objects, little detail at 1x.
- `coca_mulch`, `tobacco_seeds`: generic heaps.

## Dr. Fleur

Custom villager-scale model (1 unit = 1 px), built from the owner references `ref_a.jpg`, `ref_b.jpg`
and `concept_8x.png`:

- Sunflower head: 10x10x3 seed-disc cube with one large eye (white sclera, brown iris, black
  pupil), a green receptacle and stem behind it, and two rings of 12 thin petal planes (front
  ring tilted 16 degrees forward, back ring offset 15 degrees and darker) reaching past the head box.
- White lab coat (torso plus a coat skirt like the villager robe), light blue shirt, blue tie,
  stethoscope tubing and a steel chest piece, grey trousers, black shoes.
- Right arm: thumbs-up (upper arm, forearm bone, fist, thumb bone that counter-rotates to point up).
- Left arm: forearm forward holding a blue clipboard (paper, clip).
- Only bones rotate, cubes never do, so the model maps onto vanilla `ModelPart` trees.
- Eye tracking and blink are code (Plan 3). Hooks: bone `eye` with the 4x4 `iris` plane (move it
  by 1 px), cube `eyelid` (hidden, closed-lid texture), and a reserved closed-eye disc face
  (`blink_frame` in `dr_fleur_uv.json`) for a UV-swap blink.
- Not verified: the file was hand-written and checked only with the Pillow renderer, which reads
  the saved `.bbmodel`. It has not been opened in the Blockbench GUI or rendered in game.

## Not in this batch

Blocks, crops, GUIs, cigar burn stages, syringes, psych tools and armor (spec: no weapons or armor),
the remaining Psychedelicraft-only items.

## Sprites

<!-- sprites:start -->
| File | Id | Source | What changed | Status |
|---|---|---|---|---|
| `common/src/main/resources/assets/orangesunshine/textures/item/orangesunshine_bottle.png` | `orangesunshine_bottle` | refined original | Same corked flask and orange liquid. Clean glass outline, tan cork, one top-left glint, smooth liquid ramp instead of noise. 1.21.11 id ald52 now points at this texture. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/lsd_bottle.png` | `lsd_bottle` | refined original | Same flask. Liquid toned from neon magenta to a faint violet tint (real LSD solution is near clear). 1.21.11 id lsd25 now points at this texture. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/blotter.png` | `blotter` | refined original | Blank blotter sheet kept as a flat diamond sheet. Now a clean diamond (sheet turned 45 degrees, taller than the old 2:1 one so the print reads at 1x) with perforated tabs and paper thickness on the front edges. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/lsd_blotter.png` | `lsd_blotter` | refined original | Keeps the original blue / yellow / red / green print, redrawn as a centred print across perforated tabs. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/orangesunshine_blotter.png` | `orangesunshine_blotter` | refined original | Orange sheet kept. Printed sun in the middle (yellow disc, orange rays) over perforated tabs. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cannabis_leaf.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/weed_leaf.png` | `weed_leaf` | refined original | Same seven-leaflet cannabis leaf. Each leaflet now has a lit half, a shaded half, a midrib and serrated edges. One dark-green outline. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_cannabis_leaf.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/dried_weed_leaf.png` | `dried_weed_leaf` | refined original | Same leaf shape as weed_leaf, drooping, in cured olive-khaki instead of the muddy original. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cannabis_buds.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/weed_bud.png` | `weed_bud` | refined original | Was a flat olive blob. Now a lumpy cola of calyx clusters lit from the top-left, orange pistils, white trichome frost and sugar-leaf tips. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_cannabis_buds.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/dried_weed_bud.png` | `dried_weed_bud` | refined original | Was a grey-brown rock. Now the same cola as weed_bud, cured: olive-khaki, rust pistils, heavier frost. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cannabis_seeds.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/weed_seeds.png` | `weed_seeds` | refined original | Scattered dots replaced by five real cannabis seeds: grey-brown ovals with darker tiger mottling and a top-left shine. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/joint.png` | `joint` | refined original | Same diagonal joint. Now a cone with a tan crutch at the mouth end, white paper with green herb showing through, and a twisted tip. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/joint_using.png` | `joint (using)` | refined original | Lit variant of joint: ember and ash at the twisted end. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/weed_extract.png` | `weed_extract` | redrawn | Was a yellow puddle in a grey dish. Now true-to-life shatter: a glassy amber slab with highlights on a square of parchment. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/hash_muffin.png` | `hash_muffin` | refined original | Same muffin. Domed golden-brown top with green-brown hash flecks, pleated paper cup. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cake_bar.png` | `cake_bar` | redrawn | 448x448 photo-like original redrawn at 16x16: white disposable vape pen with a dark mouthpiece, amber oil window and the black wordmark hinted by two pixels. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/empty_bong.png` | `bong (empty)` | refined original | Same beaker bong. Glass now has a body tint, lit left edge and glints. Steel bowl on the downstem. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/filled_bong.png` | `bong (filled)` | refined original | Filled variant of the refined bong: water in the beaker base. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/empty_rig.png` | `rig (empty)` | redrawn | Was a flat gravy-boat shape. Now a real mini dab rig: egg chamber, bent neck and mouthpiece, side joint with a quartz banger. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/filled_rig.png` | `rig (filled)` | redrawn | Filled variant of the redrawn rig: water in the chamber. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/smoking_pipe.png` | `smoking_pipe` | refined original | Same briar pipe. Bowl with charred rim, wood grain, lit top-left, black vulcanite stem. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle0.png` | `opium_bottle_0` | refined original | Same corked flask, empty opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle1.png` | `opium_bottle_1` | refined original | Same corked flask, a small amount of opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle2.png` | `opium_bottle_2` | refined original | Same corked flask, half full of opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle3.png` | `opium_bottle_3` | refined original | Same corked flask, full of opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/codeine.png` | `codeine` | redrawn | 320x320 cartoon original redrawn at 16x16: white double-stacked foam cup with purple codeine syrup at the rim. No brand text. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/morphine_bottle.png` | `morphine_bottle` | refined original | Same flask, now with clear pale solution and a white pharmacy label (grey print lines). | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/coca_leaves.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/coca_leaf.png` | `coca_leaf` | refined original | Same diagonal leaf, true Erythroxylum coca look: smooth oval blade, midrib and the two curved lines either side of it that mark a real coca leaf. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/coca_seeds.png` | `coca_seeds` | redrawn | Brown specks replaced by what coca is sown from: small glossy red coca drupes. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/coca_mulch.png` | `coca_mulch` | refined original | Same green heap, now chopped leaf pieces with visible fragments instead of noise. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cocaine_powder.png` | `cocaine_powder` | refined original | Same white heap. Smooth dome lit from the top-left, crystalline glints, neutral grey outline. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cocaine_dust.png` | `cocaine_dust` | refined original | Same small pinch of powder, now a clean little dome with one glint plus loose grains. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cocaine_rock.png` | `cocaine_rock` | refined original | Same rocks, now off-white angular chunks (crack cocaine is waxy and off-white) with hard faceted shading. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/tobacco.png` | `tobacco` | refined original | Same diagonal leaf, now the broad Nicotiana blade with a pale midrib and paired lateral veins. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_tobacco.png` | `dried_tobacco` | redrawn | Was a dark mottled leaf. Now a cured (flue-cured) tobacco leaf: golden-brown blade, same shape as tobacco. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/tobacco_seeds.png` | `tobacco_seeds` | refined original | Scattered dots kept but gathered into a small heap of tiny brown seeds (real tobacco seed is dust-fine). | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cigarette.png` | `cigarette` | refined original | Same diagonal cigarette, now with a speckled cork-tipped filter, white paper with a shaded underside and tobacco showing at the open end. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/cigarette_using.png` | `cigarette (using)` | refined original | Lit variant: ember and ash. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/nic.png` | `nic` | redrawn | Was a yellow blob. Now a real nicotine e-liquid dropper bottle: translucent plastic, amber liquid, black child-proof cap, white label. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/brown_magic_mushrooms.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/brown_shrooms.png` | `brown_shrooms` | refined original | Was a single orange cap. Now two Psilocybe cubensis: caramel caps with a darker centre, dark gills, tall white stems with a blue bruise at the base. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/red_magic_mushrooms.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/red_shrooms.png` | `red_shrooms` | refined original | Same red cap, now a true Amanita muscaria: domed scarlet cap with white warts, white stem with a ring and a bulb base. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_brown_shrooms.png` | `dried_brown_shrooms` | refined original | Was a 3 px speck. Now a small heap of dried cubensis: shrivelled tan caps, twisted grey stems with blue-grey staining. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_red_shrooms.png` | `dried_red_shrooms` | refined original | Was a 3 px speck. Now dried Amanita cap pieces: curled dark orange-red chips with a few faded warts. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/peyote.png` | `peyote` | refined original | Same round button, now Lophophora williamsii: low blue-green dome with ribs, white wool tufts instead of spines and a pink flower on top. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/san_pedro.png` | `san_pedro` | refined original | Same column, now Echinopsis pachanoi: blue-green ribbed stem with areoles and short spines, a domed growing tip. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/mdma.png` | `mdma` | refined original | Same purple pressed pill, now a thick round tablet in three-quarter view with an embossed logo and a lit rim. | awaiting owner review |
| `common/src/main/resources/assets/orangesunshine/textures/item/rolling_paper.png` | `rolling_paper` | redrawn | Was a grey checker sheet. Now a real booklet of rolling papers: brown card cover with a white leaf sticking out. | awaiting owner review |
| `art/drafts/item/psych_dust.png` | `psych_dust` | new | Shared material from psych ore: violet heap in the OS psych-ore purple with pink-white glitter. | awaiting owner review |
| `art/drafts/item/sunshine_spirit.png` | `sunshine_spirit` | new | Shared material from the distillery: tall corked spirit bottle, pale gold distillate, plain paper label with an orange sun mark (OS identity). | awaiting owner review |
| `art/drafts/item/rift_salt.png` | `rift_salt` | new | Rare reality-rift drop: cluster of cubic salt crystals with a violet-teal rift sheen on the facets. | awaiting owner review |
| `art/drafts/item/crystal_meth.png` | `crystal_meth` | new | Street product (meth): colourless glass-like shards with a faint blue cast, hard facet light and glints, as the real product looks. | awaiting owner review |
| `art/drafts/item/fentanyl_powder.png` | `fentanyl_powder` | new | Street product (fentanyl): off-white powder in a small clear zip baggie, as it is sold. Baggie keeps it apart from the cocaine heap. | awaiting owner review |
| `art/drafts/item/wet_joint.png` | `wet_joint` | new | Street product (PCP): the refined joint dipped in Angel Wash, paper stained brown-amber with a wet sheen and a drip. | awaiting owner review |
| `art/drafts/item/angel_dust.png` | `angel_dust` | new | Street product (PCP powder): off-white crystalline powder in an opened folded paper bindle. | awaiting owner review |
| `art/drafts/item/nbome_blotter.png` | `nbome_blotter` | new | Street product (25B-NBOMe, provisional id): blotter sheet like lsd_blotter but a dark print (black / acid-green stripes) so it is not mistaken for LSD. | awaiting owner review |
| `art/drafts/item/flakka_gravel.png` | `flakka_gravel` | new | Street product (flakka): small white-pink crystal chunks like aquarium gravel, the real 'gravel' look. | awaiting owner review |
| `art/drafts/item/black_tar.png` | `black_tar` | new | Street product (heroin): sticky glossy black-brown tar lump on a square of foil. | awaiting owner review |
| `art/drafts/item/two_cb_pills.png` | `two_cb_pills` | new | Street product (2C-B): pink pressed tablets, as approved ('2C-B Pills (pink)'). Three tablets, centre score line. | awaiting owner review |
| `art/drafts/item/oxycodone.png` | `oxycodone` | new | Prescription: amber pharmacy vial with a white child-proof cap and a white label, the real look of dispensed oxycodone. | awaiting owner review |
| `art/drafts/item/perc_30.png` | `perc_30` | new | Prescription / counterfeit press: light-blue round 30 mg tablets, the real 'M 30' look hinted by a dark imprint. | awaiting owner review |
| `art/drafts/item/valium.png` | `valium` | new | Prescription (diazepam): round yellow 5 mg tablets with the real V-shaped cut-out. | awaiting owner review |
| `art/drafts/item/xanax.png` | `xanax` | new | Prescription (alprazolam 2 mg): the white four-segment scored 'bar'. | awaiting owner review |
| `art/drafts/item/steroids.png` | `steroids` | new | Prescription: injectable steroid vial (no PsychonautWiki page): glass vial, aluminium crimp cap, grey stopper, amber oil, white label. | awaiting owner review |
| `art/drafts/item/shade_oil.png` | `shade_oil` | new | Heroin-chain intermediate: the OS corked flask holding a near-black brown oil. | awaiting owner review |
| `art/drafts/item/angel_wash.png` | `angel_wash` | new | PCP-chain intermediate: screw-cap glass vial with a yellowish solvent wash (real liquid PCP is yellow-tinted). | awaiting owner review |
| `art/drafts/item/bitter_ink.png` | `bitter_ink` | new | 25B-chain intermediate: squat square ink bottle with a black cap and blue-black ink. | awaiting owner review |
| `art/drafts/item/glassmelt_base.png` | `glassmelt_base` | new | Meth-chain intermediate: Erlenmeyer flask of cloudy milky-blue base. | awaiting owner review |
| `art/drafts/item/shard_slurry.png` | `shard_slurry` | new | Meth-chain intermediate: shallow glass crystallising dish with wet clear shards settling in liquid. | awaiting owner review |
| `art/drafts/item/void_paste.png` | `void_paste` | new | Fentanyl-chain intermediate: small open glass jar of dark violet-black paste with a rift-purple sheen. | awaiting owner review |
| `art/drafts/item/fizz_grit.png` | `fizz_grit` | new | Flakka-chain intermediate: coarse sugary grit heap with pink-violet fizz specks. | awaiting owner review |
| `art/drafts/item/rose_dust.png` | `rose_dust` | new | 2C-B-chain intermediate: rose-pink powder heap with one rose petal on top. | awaiting owner review |
| `art/drafts/item/pill_binder.png` | `pill_binder` | new | Street-press material: pale lilac-grey pressed binder brick with powder on its faces. | awaiting owner review |
<!-- sprites:end -->
