# Art batch 1: item sprites, palette, Dr. Fleur

Status: batch 1 **reviewed by the owner** (approved with the redo list below). Batch 1b redo
**awaiting owner review** (branch `remaster-art`, not merged). The table marks each sprite.
Date: 2026-12-03
Direction: spec section 13, "16x true-to-life". 16x16 items, light from the top-left,
every colour locked to the Orange Sunshine palette, PsychonautWiki-only realism.

## What to look at

| What | File |
|---|---|
| Contact sheet, batch 1b redo only (8x and 1x, batch 1 / after, sheet stages) | `art/contact-sheets/batch-1b.png` |
| Contact sheet, batch 1 as reviewed (8x and 1x, before / after) | `art/contact-sheets/batch-1.png` |
| Palette swatch and data | `art/palette/os_palette.png`, `art/palette/os_palette.json` |
| Dr. Fleur model (Blockbench, texture embedded) | `art/models/dr_fleur.bbmodel` |
| Dr. Fleur texture (64x64) | `art/models/dr_fleur.png` |
| Dr. Fleur renders (front, side, 3/4, back) | `art/models/dr_fleur_preview.png` |
| Dr. Fleur UV map (face rects, blink frame) | `art/models/dr_fleur_uv.json` |

Counts after 1b: 44 existing ids refined or redrawn (49 sprite files with the lit / filled
variants, written to 57 texture files), 29 new ids drafted in `art/drafts/item/` (45 draft files
with the blotter sheet stages). Batch 1b changed 38 sprite files (19 ids).

## Batch 1b redo (owner review of batch 1)

Approved by the owner, kept as is: dark red-brown opium, tan corks, removed brand text, and
everything not listed below. The taller blotter diamond was approved, but the tabs are now
replaced by the torn-tab design the owner asked for in the same review.

Redone in 1b:

- **Joints.** `joint`, `joint` (using) and `wet_joint` are a real cone: off-white paper widening
  from the narrow mouth end to the far end, a cardboard crutch with its rolled end visible at the
  mouth, a twisted paper tip, crease shading, diagonal bottom-left to top-right. The lit variant
  has an ember ring, grey ash and a 1 px smoke wisp. `wet_joint` has a translucent brown stain.
  The other joint-like ids, `peyote_joint` and its lit variant, use the same cone in tan paper with
  blue-green flecks. `cigarette` is unchanged and stays straight, white, with an orange filter.
- **Blotter sheets (new ids).** `blotter_sheet` (blank), `lsd_blotter_sheet` (mandala),
  `orangesunshine_blotter_sheet` (orange sun), `nbome_blotter_sheet` (green and black spiral).
  15x15 sheet, 4x4 tabs of 3 px with 1 px perforations, one artwork across the whole sheet.
  Depletion stages `<id>_stage1..4` hold 16, 12, 8 and 4 tabs. Tabs come off from the bottom-right,
  and the torn edges are ragged. The sheet item uses the same image as stage 1.
- **Single tabs.** `blotter`, `lsd_blotter`, `orangesunshine_blotter`, `nbome_blotter` and, for
  consistency, the Psychedelicraft `lsa_blotter`: one square tab, turned about 13 degrees, showing a
  fragment of its sheet art, with ragged perforation edges.
- **Weak sprites remade.** `rolling_paper` (thin kraft booklet, label, one leaf pulled out),
  `rig` (mini dab rig: bubbler, neck with bent mouthpiece, quartz banger on the side joint, water in
  the filled variant), `shard_slurry` (beaker with spout, graduations, milky liquid, settled
  shards), `void_paste` (open steel tin of glossy violet-black paste), `fentanyl_powder` (turned zip
  baggie with a powder mound), `coca_mulch` (heap of chopped leaf chips with midribs),
  `tobacco_seeds` (split seed capsule plus a small heap of dust-fine seeds).
- **Dr. Fleur.** The right arm is lowered and swung out (upper arm Z 12 degrees, forearm
  `[116, -24, 0]`, thumb `[-126, 0, 0]`). The thumbs-up now sits at chest height beside the head
  and no longer covers the face or the lower petals. Preview re-rendered.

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
- **Blotters** (batch 1b): single tabs are one torn square tab. The sheets are separate new items
  with depletion stages (see "Batch 1b redo").
- **Brands removed:** no "CAKE" or "999 JUICE" text on `cake_bar` and `codeine`.
- **Provisional ids for the new items:** `psych_dust`, `sunshine_spirit`, `rift_salt`,
  `glassmelt_base`, `shard_slurry`, `crystal_meth`, `void_paste`, `fentanyl_powder`, `angel_wash`,
  `wet_joint`, `angel_dust`, `bitter_ink`, `nbome_blotter` (25B Blotter), `fizz_grit`,
  `flakka_gravel`, `shade_oil`, `black_tar`, `rose_dust`, `two_cb_pills`, `pill_binder`,
  `oxycodone`, `perc_30`, `valium`, `xanax`, `steroids`. Added in 1b: `blotter_sheet`,
  `lsd_blotter_sheet`, `orangesunshine_blotter_sheet`, `nbome_blotter_sheet` (stage textures
  `<id>_stage1..4`).

## Known weak sprites

Batch 1 list, all redone in 1b. Still open after 1b:

- `rolling_paper`: reads as a paper pack, but the front-on booklet can pass for a tissue box.
- `lsd_blotter` (tab): the mandala fragment is busy at 1x and reads as "colourful tab" more than
  as a piece of the mandala.

## Dr. Fleur

Custom villager-scale model (1 unit = 1 px), built from the owner references `ref_a.jpg`, `ref_b.jpg`
and `concept_8x.png`:

- Sunflower head: 10x10x3 seed-disc cube with one large eye (white sclera, brown iris, black
  pupil), a green receptacle and stem behind it, and two rings of 12 thin petal planes (front
  ring tilted 16 degrees forward, back ring offset 15 degrees and darker) reaching past the head box.
- White lab coat (torso plus a coat skirt like the villager robe), light blue shirt, blue tie,
  stethoscope tubing and a steel chest piece, grey trousers, black shoes.
- Right arm: thumbs-up at chest height beside the head (upper arm, forearm bone, fist, thumb bone
  that counter-rotates to point up). Changed in 1b so the hand no longer covers the face.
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
| File | Id | Source | Round | What changed | Status |
|---|---|---|---|---|---|
| `common/src/main/resources/assets/orangesunshine/textures/item/orangesunshine_bottle.png` | `orangesunshine_bottle` | refined original | 1 | Same corked flask and orange liquid. Clean glass outline, tan cork, one top-left glint, smooth liquid ramp instead of noise. 1.21.11 id ald52 now points at this texture. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/lsd_bottle.png` | `lsd_bottle` | refined original | 1 | Same flask. Liquid toned from neon magenta to a faint violet tint (real LSD solution is near clear). 1.21.11 id lsd25 now points at this texture. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cannabis_leaf.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/weed_leaf.png` | `weed_leaf` | refined original | 1 | Same seven-leaflet cannabis leaf. Each leaflet now has a lit half, a shaded half, a midrib and serrated edges. One dark-green outline. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_cannabis_leaf.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/dried_weed_leaf.png` | `dried_weed_leaf` | refined original | 1 | Same leaf shape as weed_leaf, drooping, in cured olive-khaki instead of the muddy original. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cannabis_buds.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/weed_bud.png` | `weed_bud` | refined original | 1 | Was a flat olive blob. Now a lumpy cola of calyx clusters lit from the top-left, orange pistils, white trichome frost and sugar-leaf tips. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_cannabis_buds.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/dried_weed_bud.png` | `dried_weed_bud` | refined original | 1 | Was a grey-brown rock. Now the same cola as weed_bud, cured: olive-khaki, rust pistils, heavier frost. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cannabis_seeds.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/weed_seeds.png` | `weed_seeds` | refined original | 1 | Scattered dots replaced by five real cannabis seeds: grey-brown ovals with darker tiger mottling and a top-left shine. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/weed_extract.png` | `weed_extract` | redrawn | 1 | Was a yellow puddle in a grey dish. Now true-to-life shatter: a glassy amber slab with highlights on a square of parchment. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/hash_muffin.png` | `hash_muffin` | refined original | 1 | Same muffin. Domed golden-brown top with green-brown hash flecks, pleated paper cup. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cake_bar.png` | `cake_bar` | redrawn | 1 | 448x448 photo-like original redrawn at 16x16: white disposable vape pen with a dark mouthpiece, amber oil window and the black wordmark hinted by two pixels. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/empty_bong.png` | `bong (empty)` | refined original | 1 | Same beaker bong. Glass now has a body tint, lit left edge and glints. Steel bowl on the downstem. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/filled_bong.png` | `bong (filled)` | refined original | 1 | Filled variant of the refined bong: water in the beaker base. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/smoking_pipe.png` | `smoking_pipe` | refined original | 1 | Same briar pipe. Bowl with charred rim, wood grain, lit top-left, black vulcanite stem. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle0.png` | `opium_bottle_0` | refined original | 1 | Same corked flask, empty opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle1.png` | `opium_bottle_1` | refined original | 1 | Same corked flask, a small amount of opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle2.png` | `opium_bottle_2` | refined original | 1 | Same corked flask, half full of opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/opium_bottle3.png` | `opium_bottle_3` | refined original | 1 | Same corked flask, full of opium. Liquid changed from purple-grey to the real dark red-brown of raw opium / laudanum; clean fill steps 0-3. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/codeine.png` | `codeine` | redrawn | 1 | 320x320 cartoon original redrawn at 16x16: white double-stacked foam cup with purple codeine syrup at the rim. No brand text. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/morphine_bottle.png` | `morphine_bottle` | refined original | 1 | Same flask, now with clear pale solution and a white pharmacy label (grey print lines). | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/coca_leaves.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/coca_leaf.png` | `coca_leaf` | refined original | 1 | Same diagonal leaf, true Erythroxylum coca look: smooth oval blade, midrib and the two curved lines either side of it that mark a real coca leaf. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/coca_seeds.png` | `coca_seeds` | redrawn | 1 | Brown specks replaced by what coca is sown from: small glossy red coca drupes. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cocaine_powder.png` | `cocaine_powder` | refined original | 1 | Same white heap. Smooth dome lit from the top-left, crystalline glints, neutral grey outline. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cocaine_dust.png` | `cocaine_dust` | refined original | 1 | Same small pinch of powder, now a clean little dome with one glint plus loose grains. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cocaine_rock.png` | `cocaine_rock` | refined original | 1 | Same rocks, now off-white angular chunks (crack cocaine is waxy and off-white) with hard faceted shading. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/tobacco.png` | `tobacco` | refined original | 1 | Same diagonal leaf, now the broad Nicotiana blade with a pale midrib and paired lateral veins. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_tobacco.png` | `dried_tobacco` | redrawn | 1 | Was a dark mottled leaf. Now a cured (flue-cured) tobacco leaf: golden-brown blade, same shape as tobacco. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cigarette.png` | `cigarette` | refined original | 1 | Same diagonal cigarette, now with a speckled cork-tipped filter, white paper with a shaded underside and tobacco showing at the open end. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/cigarette_using.png` | `cigarette (using)` | refined original | 1 | Lit variant: ember and ash. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/nic.png` | `nic` | redrawn | 1 | Was a yellow blob. Now a real nicotine e-liquid dropper bottle: translucent plastic, amber liquid, black child-proof cap, white label. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/brown_magic_mushrooms.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/brown_shrooms.png` | `brown_shrooms` | refined original | 1 | Was a single orange cap. Now two Psilocybe cubensis: caramel caps with a darker centre, dark gills, tall white stems with a blue bruise at the base. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/red_magic_mushrooms.png`<br>`common/src/main/resources/assets/orangesunshine/textures/item/red_shrooms.png` | `red_shrooms` | refined original | 1 | Same red cap, now a true Amanita muscaria: domed scarlet cap with white warts, white stem with a ring and a bulb base. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_brown_shrooms.png` | `dried_brown_shrooms` | refined original | 1 | Was a 3 px speck. Now a small heap of dried cubensis: shrivelled tan caps, twisted grey stems with blue-grey staining. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/dried_red_shrooms.png` | `dried_red_shrooms` | refined original | 1 | Was a 3 px speck. Now dried Amanita cap pieces: curled dark orange-red chips with a few faded warts. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/peyote.png` | `peyote` | refined original | 1 | Same round button, now Lophophora williamsii: low blue-green dome with ribs, white wool tufts instead of spines and a pink flower on top. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/san_pedro.png` | `san_pedro` | refined original | 1 | Same column, now Echinopsis pachanoi: blue-green ribbed stem with areoles and short spines, a domed growing tip. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/mdma.png` | `mdma` | refined original | 1 | Same purple pressed pill, now a thick round tablet in three-quarter view with an embossed logo and a lit rim. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/psych_dust.png` | `psych_dust` | new | 1 | Shared material from psych ore: violet heap in the OS psych-ore purple with pink-white glitter. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/sunshine_spirit.png` | `sunshine_spirit` | new | 1 | Shared material from the distillery: tall corked spirit bottle, pale gold distillate, plain paper label with an orange sun mark (OS identity). | owner reviewed (batch 1), no change requested |
| `art/drafts/item/rift_salt.png` | `rift_salt` | new | 1 | Rare reality-rift drop: cluster of cubic salt crystals with a violet-teal rift sheen on the facets. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/crystal_meth.png` | `crystal_meth` | new | 1 | Street product (meth): colourless glass-like shards with a faint blue cast, hard facet light and glints, as the real product looks. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/angel_dust.png` | `angel_dust` | new | 1 | Street product (PCP powder): off-white crystalline powder in an opened folded paper bindle. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/flakka_gravel.png` | `flakka_gravel` | new | 1 | Street product (flakka): small white-pink crystal chunks like aquarium gravel, the real 'gravel' look. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/black_tar.png` | `black_tar` | new | 1 | Street product (heroin): sticky glossy black-brown tar lump on a square of foil. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/two_cb_pills.png` | `two_cb_pills` | new | 1 | Street product (2C-B): pink pressed tablets, as approved ('2C-B Pills (pink)'). Three tablets, centre score line. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/oxycodone.png` | `oxycodone` | new | 1 | Prescription: amber pharmacy vial with a white child-proof cap and a white label, the real look of dispensed oxycodone. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/perc_30.png` | `perc_30` | new | 1 | Prescription / counterfeit press: light-blue round 30 mg tablets, the real 'M 30' look hinted by a dark imprint. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/valium.png` | `valium` | new | 1 | Prescription (diazepam): round yellow 5 mg tablets with the real V-shaped cut-out. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/xanax.png` | `xanax` | new | 1 | Prescription (alprazolam 2 mg): the white four-segment scored 'bar'. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/steroids.png` | `steroids` | new | 1 | Prescription: injectable steroid vial (no PsychonautWiki page): glass vial, aluminium crimp cap, grey stopper, amber oil, white label. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/shade_oil.png` | `shade_oil` | new | 1 | Heroin-chain intermediate: the OS corked flask holding a near-black brown oil. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/angel_wash.png` | `angel_wash` | new | 1 | PCP-chain intermediate: screw-cap glass vial with a yellowish solvent wash (real liquid PCP is yellow-tinted). | owner reviewed (batch 1), no change requested |
| `art/drafts/item/bitter_ink.png` | `bitter_ink` | new | 1 | 25B-chain intermediate: squat square ink bottle with a black cap and blue-black ink. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/glassmelt_base.png` | `glassmelt_base` | new | 1 | Meth-chain intermediate: Erlenmeyer flask of cloudy milky-blue base. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/fizz_grit.png` | `fizz_grit` | new | 1 | Flakka-chain intermediate: coarse sugary grit heap with pink-violet fizz specks. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/rose_dust.png` | `rose_dust` | new | 1 | 2C-B-chain intermediate: rose-pink powder heap with one rose petal on top. | owner reviewed (batch 1), no change requested |
| `art/drafts/item/pill_binder.png` | `pill_binder` | new | 1 | Street-press material: pale lilac-grey pressed binder brick with powder on its faces. | owner reviewed (batch 1), no change requested |
| `common/src/main/resources/assets/orangesunshine/textures/item/joint.png` | `joint` | redrawn | 1b | Owner redo: real cone joint. Off-white paper cone widening from the narrow mouth end, cardboard crutch (roll end visible) at the mouth, twisted paper tip at the wide end, crumple creases. Contrasts with the straight cigarette. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/joint_using.png` | `joint (using)` | redrawn | 1b | Lit variant of the cone joint: twist burnt off, glowing ember ring and grey ash at the wide end, faint 1 px smoke wisp. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/peyote_joint.png` | `peyote_joint` | redrawn | 1b | Joint-family redo: same cone as joint, rolled in unbleached tan paper with blue-green peyote flecks showing through, so it is not mistaken for the cannabis joint. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/peyote_joint_using.png` | `peyote_joint (using)` | redrawn | 1b | Lit variant of the peyote joint: ember, ash and smoke wisp. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/wet_joint.png` | `wet_joint` | new | 1b | Owner redo: the cone joint dipped in Angel Wash. The middle and wide part of the paper carry a translucent brown wet stain with a gloss highlight. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/blotter_sheet.png` | `blotter_sheet` | new | 1b | New sheet item: blank perforated blotter paper, 4x4 tabs with 1 px perforations. Same image as stage 1. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/blotter_sheet_stage1.png` | `blotter_sheet (stage1)` | new | 1b | Depletion stage 1: 16 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/blotter_sheet_stage2.png` | `blotter_sheet (stage2)` | new | 1b | Depletion stage 2: 12 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/blotter_sheet_stage3.png` | `blotter_sheet (stage3)` | new | 1b | Depletion stage 3: 8 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/blotter_sheet_stage4.png` | `blotter_sheet (stage4)` | new | 1b | Depletion stage 4: 4 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/lsd_blotter_sheet.png` | `lsd_blotter_sheet` | new | 1b | New sheet item: LSD sheet: one colourful mandala printed across all 16 tabs, 4x4 tabs with 1 px perforations. Same image as stage 1. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/lsd_blotter_sheet_stage1.png` | `lsd_blotter_sheet (stage1)` | new | 1b | Depletion stage 1: 16 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/lsd_blotter_sheet_stage2.png` | `lsd_blotter_sheet (stage2)` | new | 1b | Depletion stage 2: 12 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/lsd_blotter_sheet_stage3.png` | `lsd_blotter_sheet (stage3)` | new | 1b | Depletion stage 3: 8 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/lsd_blotter_sheet_stage4.png` | `lsd_blotter_sheet (stage4)` | new | 1b | Depletion stage 4: 4 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/orangesunshine_blotter_sheet.png` | `orangesunshine_blotter_sheet` | new | 1b | New sheet item: Orange Sunshine sheet: one orange sun across all 16 tabs, 4x4 tabs with 1 px perforations. Same image as stage 1. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/orangesunshine_blotter_sheet_stage1.png` | `orangesunshine_blotter_sheet (stage1)` | new | 1b | Depletion stage 1: 16 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/orangesunshine_blotter_sheet_stage2.png` | `orangesunshine_blotter_sheet (stage2)` | new | 1b | Depletion stage 2: 12 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/orangesunshine_blotter_sheet_stage3.png` | `orangesunshine_blotter_sheet (stage3)` | new | 1b | Depletion stage 3: 8 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/orangesunshine_blotter_sheet_stage4.png` | `orangesunshine_blotter_sheet (stage4)` | new | 1b | Depletion stage 4: 4 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/nbome_blotter_sheet.png` | `nbome_blotter_sheet` | new | 1b | New sheet item: 25B-NBOMe sheet: green and black spiral across all 16 tabs, 4x4 tabs with 1 px perforations. Same image as stage 1. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/nbome_blotter_sheet_stage1.png` | `nbome_blotter_sheet (stage1)` | new | 1b | Depletion stage 1: 16 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/nbome_blotter_sheet_stage2.png` | `nbome_blotter_sheet (stage2)` | new | 1b | Depletion stage 2: 12 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/nbome_blotter_sheet_stage3.png` | `nbome_blotter_sheet (stage3)` | new | 1b | Depletion stage 3: 8 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/nbome_blotter_sheet_stage4.png` | `nbome_blotter_sheet (stage4)` | new | 1b | Depletion stage 4: 4 tabs left, torn tabs missing with ragged perforation edges. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/blotter.png` | `blotter` | redrawn | 1b | Owner redo: one square tab torn from its sheet, slightly turned, showing a fragment of the sheet artwork with ragged perforation edges. Matches blotter_sheet. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/lsd_blotter.png` | `lsd_blotter` | redrawn | 1b | Owner redo: one square tab torn from its sheet, slightly turned, showing a fragment of the sheet artwork with ragged perforation edges. Matches lsd_blotter_sheet (tab next to the mandala centre). | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/orangesunshine_blotter.png` | `orangesunshine_blotter` | redrawn | 1b | Owner redo: one square tab torn from its sheet, slightly turned, showing a fragment of the sheet artwork with ragged perforation edges. Matches orangesunshine_blotter_sheet (sun edge and rays). | awaiting owner review (batch 1b redo) |
| `art/drafts/item/nbome_blotter.png` | `nbome_blotter` | new | 1b | Owner redo: one square tab torn from its sheet, slightly turned, showing a fragment of the sheet artwork with ragged perforation edges. Matches nbome_blotter_sheet (spiral arms). | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/lsa_blotter.png` | `lsa_blotter` | redrawn | 1b | Consistency with the new tabs: the Psychedelicraft LSA diamond redrawn as one torn tab with a morning-glory print (blue trumpet flower, white throat). | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/rolling_paper.png` | `rolling_paper` | redrawn | 1b | Owner redo: thin kraft-brown booklet, turned slightly, 1 px card edge, small cream label, one white leaf pulled half out of the top slot. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/empty_rig.png` | `rig (empty)` | redrawn | 1b | Owner redo: a real mini dab rig. Small flat-based glass bubbler, straight neck with the mouthpiece bent away at the top, side joint with a quartz banger (open bucket) on the left. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/filled_rig.png` | `rig (filled)` | redrawn | 1b | Filled variant of the redone rig: water in the bubbler. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/shard_slurry.png` | `shard_slurry` | new | 1b | Owner redo: lab beaker with a pouring spout and graduation marks, cloudy liquid and clear shards settled at the bottom. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/void_paste.png` | `void_paste` | new | 1b | Owner redo: small open steel tin seen from above with a glossy violet-black paste surface, a rift-purple swirl and a smear on the rim. | awaiting owner review (batch 1b redo) |
| `art/drafts/item/fentanyl_powder.png` | `fentanyl_powder` | new | 1b | Owner redo: small zip baggie turned slightly: red zip track and white seal strip, clear plastic with a sheen line, a shaded mound of off-white powder with crystal glints and a creased corner. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/coca_mulch.png` | `coca_mulch` | redrawn | 1b | Owner redo: heap of chopped coca leaf pieces, each chip with its own lit side and midrib, fresh and olive greens mixed, ragged outline. | awaiting owner review (batch 1b redo) |
| `common/src/main/resources/assets/orangesunshine/textures/item/tobacco_seeds.png` | `tobacco_seeds` | redrawn | 1b | Owner redo: a dried tobacco seed capsule, split at the tip, with olive sepals, and a small heap of dust-fine brown seeds in front of it (real tobacco seed is that small). | awaiting owner review (batch 1b redo) |
<!-- sprites:end -->
