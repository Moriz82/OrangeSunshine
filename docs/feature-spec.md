# Orange Sunshine Feature Specification

Date: 2026-12-03. Status: approved by the owner on 2026-12-03 ("spec approved"). Spec section 17 made this review the gate before phase 3 and before any legacy work; the gate is open.

This file is the single source of truth for every target, including the 1.16.5 and 1.12.2 branches (design spec section 12). It lists every substance, item, block, machine, recipe, mechanic, entity, villager, worldgen feature, effect and command, with expected behaviour. Plan 3 (`docs/superpowers/plans/2026-12-03-plan-3-content-1.21.11.md`) implements it on 1.21.11.

Sources: design spec `docs/superpowers/specs/2026-12-03-orangesunshine-remaster-design.md`; research `.superpowers/research/content-inventory.md`, `psychonautwiki-substances.md`, `synthetic-chains-approved.md` (binding) and `references/dr_fleur/README.md`; the R recipe and loot JSON. Wiki values marked "gaps filled" or "game-defined" are not on PsychonautWiki and are game choices.

## 0. Conventions

- **Branches.** R = current 1.21.11 code. L16 = 1.16.5. L12 = 1.12.2.
- **Ids.** All ids are canonical ids in the `orangesunshine` namespace (the 1.16.5 ids, spec section 9). R ids that change become aliases (section 14). `mc:` means the `minecraft` namespace.
- **Status words.** existing = works on R and stays. changed = stays with a different id, input, output or behaviour. restored = from L16, L12 or the parked R data. new = not in any branch. removed = gone, old id aliased.
- **Effect ids** use `orangesunshine:<visual|auditory|physical|cognitive>/<snake_case wiki effect name>`. The full wiki name is kept, so `Visual drifting` is `visual/visual_drifting` and `Auditory enhancement` is `auditory/auditory_enhancement`. Wiki variants (`Perception of eternalism`) follow the library's section 12 spelling (`cognitive/feelings_of_eternalism`). The render plan file `docs/effect-library.md` owns the list of effect modules and their shaders. This file owns which substance uses which effect. Mismatches are reconciled by the controller.
- **Tiers.** threshold, light, common, strong, heavy (section 3).
- **Game ticks.** 20 ticks are 1 second. 24000 ticks are 1 Minecraft day.

## 1. Content rule (owner decision 2026-12-03, binding)

1. Original Orange Sunshine chains keep their real item names, including the existing reagent items: ergot to lysergic acid to LSD, opium and morphine, DMT, mescaline, cocaine, cannabis, and the existing ketamine chain.
2. No quantities, temperatures, conditions or procedure text appear anywhere a player reads them: recipes shown in recipe viewers, tooltips and how-to books. Potency words in tooltips are the only "amount" a player sees.
3. New synthetic substances use the owner-approved chains in section 5.2 exactly. They have real product names and real natural-source names. Their intermediates are made-up names that match no real chemical.
4. Recipe JSON keeps vanilla item counts where a recipe needs them (crafting grids, stack outputs). These are game counts, not real-world amounts. New synthetic-chain recipes use one of each input and give one output.
5. Machine steps are named by machine only (mixing table, bunsen burner, tray, compound extractor, compound compressor, fridge, drying table, mortar and pestle, distillery).

## 2. Judgment calls for the owner gate

Spec section 17 asks this file to list every judgment call. Each one is a default that Plan 3 builds unless the owner changes it.

1. **Meth and PCP inputs collide.** The approved chains make both Glassmelt Base (meth) and Angel Wash (PCP) from Psych Dust + Sunshine Spirit on the mixing table. Ruled (R24): a third mixing input tells them apart, glass pane for Glassmelt Base (meth) and feather for Angel Wash (PCP).
2. **Shade Oil machine.** The approved list names no machine for Shade Oil (Psych Dust + Sunshine Spirit). Default: compound extractor, so it does not collide with the mixing table recipes.
3. **Iron drying table merges into the drying table.** Spec section 9: one block per machine role. `iron_drying_table` becomes an alias of `drying_table`. Its faster timing config (`ironDryingTableTickDuration`) is removed. The L16 `drying_table_crafting` recipes convert to the `drying` type.
4. **Dealer POI moves to the mixing table.** ShmokeStackz takes the drying table POI back (as on L16). Two professions cannot share one POI block. The drug dealer moves to the mixing table.
5. **ShmokeStackz is a villager profession only.** The L12 `shmoke_stackz` entity becomes the `shmokestackz` profession. Its old entity id is aliased to `minecraft:villager` with that profession on load.
6. **Red and brown shrooms.** L16 crop blocks and items `red_shrooms` and `brown_shrooms` are restored (placeable like sweet berries, edible). The R recipes that dry vanilla mushrooms now give `red_shrooms` and `brown_shrooms` (a second survival source). Both map to the one `psilocybin` substance.
7. **Peyote.** `peyote` becomes an edible item again. `peyote_seeds` is restored and places `peyote_plant`.
8. **Ayahuasca.** The vine block is `ayahuasca` with block item `ayahuasca_block`. The item `ayahuasca` is the drinkable brew (issue #2). The brew recipe gains the vine as an input (vine + root bark + water + bowl), because real ayahuasca needs both plants. The brew leaves the pipe and bong lists.
9. **ALD-52 and 5-MeO-DMT become own substances.** R merged them into `lsd` and `dmt`. PsychonautWiki gives them their own pages, timelines and effects.
10. **LSA blotter.** `lsa_blotter` applied `lsd` on R. It now applies `lsa`.
11. **Rolling paper.** `rolling_paper` had no use. Joints, cigarettes, cigars and peyote joints use it instead of plain paper.
12. **Uses for dead Psychedelicraft items.** `sulfur_powder` makes gunpowder with charcoal. `salt_powder` cures rotten flesh into leather. `manganese_dioxide_powder` tints glass purple. `ergopeptine_crystals` and `dissolved_ergopeptines_acid` lead to `lysergic_acid`. `dried_weed_leaf` smokes at threshold. `dried_coca_leaves` can be chewed. `tomato_leaf` and `vomit` compost.
13. **Kava source.** Kava has a substance and a fluid on R but no source. Ruled (R24): the dealer sells a bowl of kava (level 2), and a wild kava plant grows in jungle biomes (block `kava_plant`, item `kava_root`, worldgen in section 11).
14. **Bottle recipe.** The parked `bottle` recipe gives 8, but a bottle stacks to 1. Default: output 1.
15. **Molotov removal.** `molotov_cocktail` aliases to `bottle`. Its entity, damage types `molotov` and `self_molotov`, and config `disableMolotovs` are removed. The damage types stay registered for old death messages.
16. **Opium and heroin timelines.** The wiki Opium page has no durations. Opium uses Morphine oral (tincture) and Morphine intravenous (pipe, fast onset).
17. **Psilocybin item.** The 1.12.2 `psilocybin` item comes from `mushroom_cubensis` in the compound extractor and is strong.
18. **Fentanyl potency.** `fentanyl_powder` is heavy on its own. Anything on top reaches the fentanyl overdose line.
19. **Prescription stacking.** Dealer and player-pressed counterfeit PERC-30 carry a hidden contents component, so they do not stack with pharmacy PERC-30. The tooltip is identical. Contents show only after the first use from that stack.
20. **Smoker's cough.** The 1.16.5 todo "cake bar with cancer": heavy cumulative smoking (nicotine and cannabis smoked units over the last 3 Minecraft days) adds a cough sound and a short Slowness I. No permanent harm.
21. **Ergot drop.** Breaking mature wheat or rye drops `ergorot_infected_wheat` with chance 1 in 20 (L16). The R recipe wheat + water bucket keeps working as a second source.
22. **Steroids.** No PsychonautWiki page. Physical-only: `physical/strength_enhancement` (game-only effect, added to the effect library in reconcile) and `physical/appetite_enhancement`.
23. **Psychedelic overdose.** Ruled (R24): classic psychedelics (LSD, ALD-52, psilocybin, mescaline, LSA, DMT, 5-MeO-DMT, 2C-B) have no damage overdose. They have only bad-trip and intensity effects: heavy tier gives the strongest visuals, loss of HUD and the bad-trip effects (`cognitive/anxiety`, `cognitive/paranoia`, `cognitive/feelings_of_impending_doom`). 25B-NBOMe keeps a damage overdose. Its seizure is pending the owner (judgment call 25).
24. **Blotter sheets.** Owner addition 2026-12-03, details in 6.1. Tabs tear off with sneak + use, not with a crafting recipe. A printed sheet replaces the L12 bulk recipes `lsd_blotter_bulk` and `orangesunshine_blotter_bulk`, so they are not restored. The planned new item `25b_blotter` is renamed `nbome_blotter` before any release, so it needs no alias. The sheet shows no tab count in its tooltip (content rule).
25. **Seizure depiction.** Decided (owner, 2026-12-03): seizures are an implemented effect, `physical/seizure`, built as a no-flash collapse event. The player sees strong camera shake, a dimmed and narrowing vignette and muffled sound. Input is locked and the pose is forced to crouch or prone for a few seconds. A short dazed after-effect follows (slowness and nausea). Nothing flashes, and the 3 Hz limit (R23) applies. Triggers: heavy-tier doses of substances whose PsychonautWiki list includes seizures, namely 25B-NBOMe, methamphetamine, flakka, MDMA, MDA, PMA and atropine (stimulant and hallucinogen overdose). Classic psychedelics stay excluded (R24). The docs model no benzodiazepine withdrawal, so it is no trigger. Plan 3 owns the trigger, chance and cooldown. Plan 4 owns the client presentation module. Open question 16.4 is resolved.

## 3. Dose, potency, timeline and tolerance model

### 3.1 Tiers and units

| Tier | Units per dose | Accumulated band | Tooltip |
|---|---|---|---|
| threshold | 0.5 | 0.5 to under 1 | `Potency: threshold` |
| light | 1 | 1 to under 3 | `Potency: light` |
| common | 3 | 3 to under 6 | `Potency: common` |
| strong | 6 | 6 to under 10 | `Potency: strong` |
| heavy | 10 | 10 and more | `Potency: heavy` |

- Each consumable item or use (one bong rip, one tab, one drink) has a fixed tier, listed in section 4.2. The tooltip line is `Potency: <tier>` in the item's lore colour. Bongs, pipes and rigs show the tier of the item in the off hand.
- **Stacking.** A dose adds its units to the substance's accumulated units. Effective units are `units x (1 - tolerance)`. The tier band of the effective units sets the tier. Owner examples: 1 bong rip is light (1), 3 rips are common (3), 1 tab is common (3), a bottle is heavy (10).
- A dose taken during the onset or come-up adds units and keeps the current phase. A dose taken during the peak or offset adds units and restarts the come-up. A dose taken during the after-effects starts a new timeline. Accumulated units are capped at 30 (three heavy doses), so repeated use cannot grow them without bound.
- Effect intensity: each effect has a start tier. Its intensity is 0 below the start tier and rises linearly to 1 at heavy, multiplied by the timeline curve (0 at the onset start, 1 through the peak, 0 at the end of the offset) and the effect weight.

### 3.2 Timeline compression

- Each route has wiki phases: onset, come-up, peak, offset and after-effects. The wiki gives ranges. The game uses the midpoint.
- `ticks = wikiMinutes x 1000/60 x timeScale`. With `timeScale` 1.0, one wiki hour is one Minecraft hour (1000 ticks, 50 seconds). Tolerance uses the same factor: one wiki day is one Minecraft day.
- If onset + come-up + peak + offset is under `minActiveTicks` (default 1200, 60 seconds), those four phases scale up together to 1200. After-effects never scale up. This keeps very short substances (DMT, salvia, smoked nicotine) visible.
- Config `balancing.substances.timeScale` (default 1.0, range 0.1 to 10) and `minActiveTicks` (default 1200).

### 3.3 Tolerance

- Each substance has a tolerance value from -0.3 to 0.9. A completed dose adds `gain x units / 3`. Tolerance decays by half every half-life. The half-life and baseline are wiki values converted at one wiki day = one Minecraft day (24000 ticks). Values in section 4.1.
- **Cross-tolerance.** A dose also adds half its gain to every other member of its tolerance group (section 4.4).
- **Reverse tolerance** (kava): the gain is negative, so later doses hit harder, down to -0.3.

### 3.4 Per-player state (design spec section 11A)

- The server keeps, per player, a compact array indexed by substance: accumulated units, phase, ticks in phase, tolerance. Only players with an active substance tick.
- The server sends a packet only when a dose, a tier or a phase changes. The client evaluates the timeline curve and the effect intensities locally every frame and hands them to the render backend as an `EffectFrame`.

## 4. Substances

36 substances with a substance file, plus 6 game-only states (section 4.8). Nutmeg is out of scope (spec section 4). Amanita muscaria would be a new substance and is not added.

### 4.1 Substance list

| Id | PsychonautWiki page | Display | Old drug ids (aliases) | Tolerance group | Half-life (MC days) | Baseline (MC days) | Gain per common dose | Notes |
|---|---|---|---|---|---|---|---|---|
| `cannabis` | [Cannabis](https://psychonautwiki.org/wiki/Cannabis) | Cannabis | `weed` | cannabinoid | 10.5 | 17.5 | 0.1 |  |
| `nicotine` | [Nicotine](https://psychonautwiki.org/wiki/Nicotine) | Nicotine | `tobacco`, `nic` | none | 5 | 10.5 | 0.15 | Wiki: tolerance after 1-2 uses; dizziness fades first. |
| `cocaine` | [Cocaine](https://psychonautwiki.org/wiki/Cocaine) | Cocaine | `coccaine` | dopaminergic_stimulant | 5 | 10.5 | 0.1 |  |
| `lsd` | [LSD](https://psychonautwiki.org/wiki/LSD) | LSD | `lsd_bottle`, `lsd_blotter` | serotonergic_psychedelic | 2 | 5 | 0.6 | Wiki: tolerance forms within hours, gone after 5 days. |
| `ald52` | [ALD-52](https://psychonautwiki.org/wiki/ALD-52) | ALD-52 | `orangesunshine_bottle`, `orangesunshine_blotter` | serotonergic_psychedelic | 6 | 14 | 0.6 | Split from the R `lsd` type. |
| `psilocybin` | [Psilocybin mushrooms](https://psychonautwiki.org/wiki/Psilocybin_mushrooms) | Psilocybin | `red_shrooms`, `brown_shrooms` | serotonergic_psychedelic | 3 | 7 | 0.6 | Red and brown shrooms are flavours of one substance (different effect weights, see 2.8). |
| `mescaline` | [Mescaline](https://psychonautwiki.org/wiki/Mescaline) | Mescaline | `peyote` | serotonergic_psychedelic | 3 | 7 | 0.6 |  |
| `lsa` | [LSA](https://psychonautwiki.org/wiki/LSA) | LSA | - | serotonergic_psychedelic | 3.5 | 7 | 0.6 | Half-life not on wiki (baseline 7 days); half set to 3.5 days. |
| `two_cb` | [2C-B](https://psychonautwiki.org/wiki/2C-B) | 2C-B | - | serotonergic_psychedelic_receive_only | 3 | 7 | 0.15 | Wiki: slow tolerance; receives group tolerance, does not give it. |
| `25b_nbome` | [25B-NBOMe](https://psychonautwiki.org/wiki/25B-NBOMe) | 25B-NBOMe | - | serotonergic_psychedelic | 7 | 14 | 0.6 |  |
| `dmt` | [DMT](https://psychonautwiki.org/wiki/DMT) | DMT | `dmt_5_meo (old merged id)` | none | - | - | 0 | Wiki: no tolerance, no cross-tolerance. |
| `5_meo_dmt` | [5-MeO-DMT](https://psychonautwiki.org/wiki/5-MeO-DMT) | 5-MeO-DMT | - | none | 1 h | 2 h | 0.3 | Wiki: half 1 h, baseline 2 h. |
| `ayahuasca` | [Ayahuasca](https://psychonautwiki.org/wiki/Ayahuasca) | Ayahuasca | - | none | - | - | 0 | Wiki: no tolerance. Acts as MAOI in interactions. |
| `salvia` | [Salvinorin A](https://psychonautwiki.org/wiki/Salvinorin_A) | Salvia | - | none | - | - | 0 | Wiki: no tolerance, no cross-tolerance. |
| `opium` | [Opium](https://psychonautwiki.org/wiki/Opium) | Opium | - | opioid | 5 | 10.5 | 0.1 | Wiki Opium page has no durations or tolerance: Morphine values used. |
| `morphine` | [Morphine](https://psychonautwiki.org/wiki/Morphine) | Morphine | - | opioid | 5 | 10.5 | 0.1 | Wiki: cross-tolerance with all opioids; half/baseline from opioid pages. |
| `codeine` | [Codeine](https://psychonautwiki.org/wiki/Codeine) | Codeine | - | opioid | 5 | 10.5 | 0.1 |  |
| `heroin` | [Heroin](https://psychonautwiki.org/wiki/Heroin) | Heroin | - | opioid | 5 | 10.5 | 0.1 |  |
| `oxycodone` | [Oxycodone](https://psychonautwiki.org/wiki/Oxycodone) | Oxycodone | - | opioid | 5 | 10.5 | 0.1 |  |
| `fentanyl` | [Fentanyl](https://psychonautwiki.org/wiki/Fentanyl) | Fentanyl | - | opioid | 5 | 10.5 | 0.1 |  |
| `kratom` | [Kratom](https://psychonautwiki.org/wiki/Kratom) | Kratom | - | opioid | 5 | 10.5 | 0.1 | Wiki: cross-tolerance with all opioids. |
| `alcohol` | [Alcohol](https://psychonautwiki.org/wiki/Alcohol) | Alcohol | - | gabaergic_depressant | 5 | 10.5 | 0.05 |  |
| `kava` | [Kava](https://psychonautwiki.org/wiki/Kava) | Kava | - | gabaergic_depressant | 7 | 7 | -0.05 | Reverse tolerance (wiki): each dose makes the next one stronger, floor -0.3. Wiki has no durations: timeline is game-defined. |
| `diazepam` | [Diazepam](https://psychonautwiki.org/wiki/Diazepam) | Valium (diazepam) | - | benzodiazepine | 5 | 10.5 | 0.1 | Wiki: baseline 7-14 days; half set to 5 days. |
| `alprazolam` | [Alprazolam](https://psychonautwiki.org/wiki/Alprazolam) | Xanax (alprazolam) | - | benzodiazepine | 5 | 10.5 | 0.1 | Wiki: baseline 7-14 days; half set to 5 days. |
| `caffeine` | [Caffeine](https://psychonautwiki.org/wiki/Caffeine) | Caffeine | - | none | 5 | 10.5 | 0.1 | Wiki: half 3-7 days; baseline set to 10.5 days. |
| `methamphetamine` | [Methamphetamine](https://psychonautwiki.org/wiki/Methamphetamine) | Meth | - | dopaminergic_stimulant | 5 | 10.5 | 0.15 |  |
| `flakka` | [α-PVP](https://psychonautwiki.org/wiki/α-PVP) | Flakka | - | dopaminergic_stimulant | 5 | 10.5 | 0.15 |  |
| `bath_salts` | [MDPV](https://psychonautwiki.org/wiki/MDPV) | Bath salts (MDPV) | - | dopaminergic_stimulant | 5 | 10.5 | 0.15 | Wiki has no tolerance values: stimulant defaults. |
| `mdma` | [MDMA](https://psychonautwiki.org/wiki/MDMA) | MDMA | - | dopaminergic_stimulant | 30 | 75 | 0.2 | Wiki: half about 1 month, baseline about 2.5 months. |
| `mda` | [MDA](https://psychonautwiki.org/wiki/MDA) | MDA | - | dopaminergic_stimulant | 3 | 7 | 0.3 |  |
| `pma` | [PMA](https://psychonautwiki.org/wiki/PMA) | PMA | - | dopaminergic_stimulant | 5 | 10.5 | 0.1 | Wiki has no timeline or tolerance: game-defined. |
| `ketamine` | [Ketamine](https://psychonautwiki.org/wiki/Ketamine) | Ketamine | - | dissociative | 14 | 28 | 0.1 |  |
| `pcp` | [PCP](https://psychonautwiki.org/wiki/PCP) | PCP | - | dissociative | 5 | 10.5 | 0.1 |  |
| `atropine` | [Datura](https://psychonautwiki.org/wiki/Datura) | Deliriant (atropine) | - | deliriant | 5 | 10.5 | 0.05 | Covers belladonna and jimsonweed. |
| `steroids` | none | Steroids | - | none | - | - | 0 | No PsychonautWiki page. Game-defined, physical-only. |

### 4.2 Items, routes and potency

| Item or use | Substance | Route | Tier | How | Status |
|---|---|---|---|---|---|
| `weed_joint` | `cannabis` | smoked | light | smoke (8 puffs) | changed (id) |
| `bong + dried_weed_bud` | `cannabis` | smoked | light | one rip, bud in off hand | existing |
| `smoking_pipe + dried_weed_bud` | `cannabis` | smoked | light | one hit, bud in off hand | existing |
| `rig + weed_extract` | `cannabis` | smoked | strong | one dab, extract in off hand | existing |
| `weed_extract` | `cannabis` | oral | strong | eat | changed (usable, issue #1) |
| `hash_muffin` | `cannabis` | oral | common | eat | existing |
| `cake_bar` | `cannabis` | smoked | common | vape puff (durability) | existing |
| `cannabis_tea (fluid)` | `cannabis` | oral | light | drink | existing |
| `cigarette` | `nicotine` | smoked | light | smoke | existing |
| `cigar` | `nicotine` | smoked | common | smoke | existing |
| `bong/smoking_pipe + dried_tobacco` | `nicotine` | smoked | light | one hit | existing |
| `sourin_air` | `nicotine` | smoked | light | vape puff (+ caffeine threshold) | existing |
| `nic` | `nicotine` | oral | common | drink | changed (usable, issue #1) |
| `cocaine_dust` | `cocaine` | insufflated | light | snort | existing |
| `cocaine_powder` | `cocaine` | insufflated | common | snort | existing |
| `bong/smoking_pipe + cocaine_rock` | `cocaine` | smoked | strong | one hit | restored (L16 bong) |
| `cocaine_syringe` | `cocaine` | intravenous | strong | inject | changed (R had no effect) |
| `coke_cake (slice)` | `cocaine` | oral | light | eat slice | existing |
| `coca_tea (fluid)` | `cocaine` | oral | threshold | drink | existing |
| `cocaine (fluid)` | `cocaine` | oral | common | drink | existing |
| `lsd_blotter` | `lsd` | sublingual | common | eat (one tab) | existing |
| `lsd_bottle` | `lsd` | oral | heavy | drink (whole bottle) | changed (id) |
| `orangesunshine_blotter` | `ald52` | sublingual | common | eat (one tab) | changed (substance ald52) |
| `orangesunshine_bottle` | `ald52` | oral | heavy | drink | changed (id, substance) |
| `red_shrooms` | `psilocybin` | oral | light | eat | restored (block + item) |
| `brown_shrooms` | `psilocybin` | oral | light | eat | restored (block + item) |
| `dried_red_shrooms` | `psilocybin` | oral | common | eat | existing |
| `dried_brown_shrooms` | `psilocybin` | oral | common | eat | existing |
| `mushroom_cubensis` | `psilocybin` | oral | light | eat | new (1.12.2 assets) |
| `psilocybin` | `psilocybin` | oral | strong | eat | new (1.12.2 assets) |
| `peyote` | `mescaline` | oral | light | eat | changed (edible item, no longer places plant) |
| `dried_peyote` | `mescaline` | oral | common | eat | existing |
| `san_pedro` | `mescaline` | oral | light | eat | existing |
| `mescaline` | `mescaline` | oral | strong | drink | existing |
| `mescaline_tea` | `mescaline` | oral | common | drink | existing |
| `peyote_juice (fluid)` | `mescaline` | oral | light | drink | existing |
| `peyote_joint` | `mescaline` | smoked | light | smoke (+ nicotine threshold) | existing |
| `lsa_blotter` | `lsa` | sublingual | common | eat | changed (substance lsa, was lsd) |
| `morning_glory_extract (fluid)` | `lsa` | oral | light | drink | existing |
| `two_cb` | `two_cb` | oral | common | eat (pink pill) | existing |
| `nbome_blotter` | `25b_nbome` | sublingual | common | eat (one tab) | new |
| `smoking_pipe/bong + dmt` | `dmt` | smoked | strong | one hit | existing |
| `rig + dmt` | `dmt` | smoked | heavy | one dab | existing |
| `smoking_pipe/bong + dmt_5_meo` | `5_meo_dmt` | smoked | strong | one hit | changed (own substance) |
| `rig + dmt_5_meo` | `5_meo_dmt` | smoked | heavy | one dab | changed (own substance) |
| `ayahuasca` | `ayahuasca` | oral | strong | drink (issue #2) | changed (drinkable; removed from pipe/bong) |
| `dried_salvia in smoking_pipe/bong` | `salvia` | smoked | common | one hit | existing |
| `salvia_extract` | `salvia` | smoked | strong | smoke | existing |
| `salvia_leaves` | `salvia` | sublingual | light | chew (eat) | changed (new use) |
| `opium_bottle_3` | `opium` | oral | common | drink | existing |
| `opium_pipe` | `opium` | smoked | common | smoke (durability) | existing |
| `morphine_bottle` | `morphine` | oral | common | drink | existing |
| `morphine_syringe` | `morphine` | intravenous | strong | inject | changed (R had no effect) |
| `codeine` | `codeine` | oral | common | drink | existing |
| `smoking_pipe/bong + black_tar` | `heroin` | smoked | strong | one hit | new |
| `oxycodone` | `oxycodone` | oral | common | eat (pill) | new |
| `perc_30` | `oxycodone` | oral | common | eat (pill); may be laced (4.7) | new |
| `fentanyl_powder` | `fentanyl` | insufflated | heavy | snort | new |
| `kratom_powder` | `kratom` | oral | common | eat | existing |
| `alcohol fluids (all mash drinks)` | `alcohol` | oral | light | one drink; distilled fluids common, twice distilled strong | existing |
| `kava (fluid)` | `kava` | oral | light | drink | existing (source: dealer trade, 10.1) |
| `kava_root` | `kava` | oral | light | chew (wild kava plant, section 11) | new |
| `valium` | `diazepam` | oral | common | eat (pill) | new |
| `xanax` | `alprazolam` | oral | common | eat (pill) | new |
| `coffee (fluid)` | `caffeine` | oral | light | drink | existing |
| `caffeine (fluid)` | `caffeine` | oral | common | drink | existing |
| `coffee_beans` | `caffeine` | oral | threshold | eat | changed (new use) |
| `smoking_pipe/bong + crystal_meth` | `methamphetamine` | smoked | strong | one hit | new |
| `crystal_meth` | `methamphetamine` | insufflated | common | snort | new |
| `flakka_gravel` | `flakka` | smoked | common | smoke (eat action) | new |
| `obsidian_dust` | `bath_salts` | insufflated | common | snort | existing |
| `bath_salts (fluid)` | `bath_salts` | oral | common | drink | existing |
| `mdma` | `mdma` | oral | common | eat | existing |
| `mda` | `mda` | oral | common | eat | existing |
| `pma` | `pma` | oral | common | eat | existing |
| `ketamine_powder` | `ketamine` | insufflated | common | snort | existing |
| `ketamine_vial` | `ketamine` | intramuscular | strong | inject | existing |
| `wet_joint` | `pcp` | smoked | common | smoke (8 puffs) | new |
| `angel_dust` | `pcp` | insufflated | common | snort | new |
| `belladonna_berries` | `atropine` | oral | common | eat | existing |
| `dried_belladonna_leaf in smoking_pipe/bong` | `atropine` | smoked | common | one hit | existing |
| `dried_jimsonweed_leaf in smoking_pipe/bong` | `atropine` | smoked | light | one hit | existing |
| `belladonna_extract / jimsonweed_extract (fluid)` | `atropine` | oral | strong | drink | existing |
| `steroids` | `steroids` | oral | common | eat (pill) | new |
| `bong/smoking_pipe + dried_weed_leaf` | `cannabis` | smoked | threshold | one hit | changed (new use, L12 bong) |
| `dried_coca_leaves` | `cocaine` | oral | threshold | chew (eat) | changed (new use) |

Bong, pipe and rig: hold the device in the main hand and the substance in the off hand, then use. The device tooltip says so, and using it with an empty off hand shows the action-bar hint `Hold something to smoke in your off hand` (issue: CurseForge users could not find this).

### 4.3 Timelines per route

Minutes are wiki midpoints. Ticks are at `timeScale` 1.0, after the `minActiveTicks` scale-up. "x" is the scale-up factor.

| Substance | Route | Wiki source | Onset | Come-up | Peak | Offset | After | Ticks (onset/come-up/peak/offset/after) | x |
|---|---|---|---|---|---|---|---|---|---|
| `cannabis` | smoked | Cannabis smoked | 5 | 7.5 | 30 | 210 | 112.5 | 84/125/500/3500/1875 | 1.00 |
| `cannabis` | oral | Cannabis oral | 40 | 45 | 90 | 300 | 540 | 667/750/1500/5000/9000 | 1.00 |
| `nicotine` | smoked | Nicotine smoked | 0.2 | 0.1 | 3.5 | 30 | 0 | 6/4/124/1065/0 | 2.13 |
| `nicotine` | oral | Nicotine oral | 30 | 75 | 75 | 180 | 180 | 500/1250/1250/3000/3000 | 1.00 |
| `cocaine` | insufflated | Cocaine insufflated | 6.5 | 8.5 | 11.8 | 17.5 | 0 | 176/231/319/475/0 | 1.63 |
| `cocaine` | smoked | Cocaine smoked | 0.1 | 1.5 | 6 | 3 | 0 | 11/170/679/340/0 | 6.79 |
| `cocaine` | intravenous | Cocaine intravenous | 0.1 | 1.5 | 6 | 3 | 0 | 11/170/679/340/0 | 6.79 |
| `cocaine` | oral | Cocaine oral | 35 | 45 | 120 | 17.5 | 0 | 583/750/2000/292/0 | 1.00 |
| `lsd` | sublingual | LSD sublingual | 22.5 | 67.5 | 240 | 240 | 1800 | 375/1125/4000/4000/30000 | 1.00 |
| `lsd` | oral | LSD sublingual | 22.5 | 67.5 | 240 | 240 | 1800 | 375/1125/4000/4000/30000 | 1.00 |
| `ald52` | sublingual | ALD-52 oral | 30 | 90 | 240 | 240 | 840 | 500/1500/4000/4000/14000 | 1.00 |
| `ald52` | oral | ALD-52 oral | 30 | 90 | 240 | 240 | 840 | 500/1500/4000/4000/14000 | 1.00 |
| `psilocybin` | oral | Psilocybin mushrooms oral | 32.5 | 75 | 135 | 180 | 840 | 542/1250/2250/3000/14000 | 1.00 |
| `mescaline` | oral | Mescaline oral | 67.5 | 90 | 300 | 150 | 1260 | 1125/1500/5000/2500/21000 | 1.00 |
| `mescaline` | smoked | Mescaline oral | 67.5 | 90 | 300 | 150 | 1260 | 1125/1500/5000/2500/21000 | 1.00 |
| `lsa` | sublingual | LSA oral (gaps filled) | 105 | 0 | 270 | 120 | 810 | 1750/0/4500/2000/13500 | 1.00 |
| `lsa` | oral | LSA oral (gaps filled) | 105 | 0 | 270 | 120 | 810 | 1750/0/4500/2000/13500 | 1.00 |
| `two_cb` | oral | 2C-B oral | 30 | 75 | 75 | 180 | 180 | 500/1250/1250/3000/3000 | 1.00 |
| `25b_nbome` | sublingual | 25B-NBOMe sublingual | 30 | 60 | 300 | 180 | 240 | 500/1000/5000/3000/4000 | 1.00 |
| `dmt` | smoked | DMT smoked | 0.5 | 2 | 5 | 3.5 | 35 | 55/218/545/382/583 | 6.55 |
| `5_meo_dmt` | smoked | 5-MeO-DMT smoked | 0.5 | 0.8 | 10 | 15 | 37.5 | 23/37/456/684/625 | 2.74 |
| `ayahuasca` | oral | Ayahuasca oral (gaps filled) | 40 | 0 | 90 | 90 | 270 | 667/0/1500/1500/4500 | 1.00 |
| `salvia` | smoked | Salvinorin A smoked (gaps filled) | 0.6 | 0 | 25.9 | 25.9 | 37.5 | 14/0/593/593/625 | 1.37 |
| `salvia` | sublingual | Salvinorin A sublingual (gaps filled) | 15 | 0 | 22.5 | 22.5 | 75 | 300/0/450/450/1250 | 1.20 |
| `opium` | oral | Morphine oral | 20 | 30 | 150 | 90 | 0 | 333/500/2500/1500/0 | 1.00 |
| `opium` | smoked | Morphine intravenous | 0.2 | 3.5 | 120 | 75 | 0 | 4/58/2000/1250/0 | 1.00 |
| `morphine` | oral | Morphine oral | 20 | 30 | 150 | 90 | 0 | 333/500/2500/1500/0 | 1.00 |
| `morphine` | intravenous | Morphine intravenous | 0.2 | 3.5 | 120 | 75 | 0 | 4/58/2000/1250/0 | 1.00 |
| `codeine` | oral | Codeine oral | 37.5 | 90 | 240 | 180 | 0 | 625/1500/4000/3000/0 | 1.00 |
| `heroin` | smoked | Heroin smoked | 0.1 | 0.1 | 22.5 | 22.5 | 20 | 3/3/597/597/333 | 1.59 |
| `oxycodone` | oral | Oxycodone oral | 20 | 90 | 90 | 60 | 0 | 333/1500/1500/1000/0 | 1.00 |
| `fentanyl` | insufflated | Fentanyl insufflated (gaps filled) | 22.5 | 0 | 63.8 | 63.8 | 0 | 375/0/1062/1062/0 | 1.00 |
| `kratom` | oral | Kratom oral (gaps filled) | 30 | 0 | 120 | 180 | 0 | 500/0/2000/3000/0 | 1.00 |
| `alcohol` | oral | Alcohol oral | 3.5 | 30 | 60 | 82.5 | 1620 | 58/500/1000/1375/27000 | 1.00 |
| `kava` | oral | Kava oral (game-defined) | 20 | 20 | 90 | 90 | 120 | 333/333/1500/1500/2000 | 1.00 |
| `diazepam` | oral | Diazepam oral (gaps filled) | 30 | 0 | 75 | 255 | 1440 | 500/0/1250/4250/24000 | 1.00 |
| `alprazolam` | oral | Alprazolam oral | 22.5 | 70 | 90 | 180 | 900 | 375/1167/1500/3000/15000 | 1.00 |
| `caffeine` | oral | Caffeine oral | 7.5 | 37.5 | 75 | 95 | 270 | 125/625/1250/1583/4500 | 1.00 |
| `methamphetamine` | smoked | Methamphetamine smoked | 0.1 | 0.1 | 120 | 120 | 780 | 2/2/2000/2000/13000 | 1.00 |
| `methamphetamine` | insufflated | Methamphetamine insufflated | 4 | 4 | 135 | 180 | 900 | 67/67/2250/3000/15000 | 1.00 |
| `flakka` | smoked | α-PVP smoked (gaps filled) | 0.7 | 0 | 4.5 | 22.5 | 120 | 29/0/195/976/2000 | 2.60 |
| `bath_salts` | insufflated | MDPV oral (used for insufflated) | 22.5 | 0 | 150 | 75 | 1500 | 375/0/2500/1250/25000 | 1.00 |
| `bath_salts` | oral | MDPV oral | 22.5 | 0 | 150 | 75 | 1500 | 375/0/2500/1250/25000 | 1.00 |
| `mdma` | oral | MDMA oral | 37.5 | 22.5 | 120 | 75 | 1800 | 625/375/2000/1250/30000 | 1.00 |
| `mda` | oral | MDA oral | 60 | 30 | 195 | 150 | 1560 | 1000/500/3250/2500/26000 | 1.00 |
| `pma` | oral | PMA oral (game-defined) | 60 | 60 | 180 | 120 | 720 | 1000/1000/3000/2000/12000 | 1.00 |
| `ketamine` | insufflated | Ketamine insufflated | 2 | 10 | 30 | 45 | 420 | 33/167/500/750/7000 | 1.00 |
| `ketamine` | intramuscular | Ketamine intramuscular | 3 | 15 | 45 | 90 | 0 | 50/250/750/1500/0 | 1.00 |
| `pcp` | smoked | PCP smoked | 11 | 30 | 150 | 90 | 1560 | 183/500/2500/1500/26000 | 1.00 |
| `pcp` | insufflated | PCP insufflated | 16.5 | 60 | 150 | 90 | 1560 | 275/1000/2500/1500/26000 | 1.00 |
| `atropine` | oral | Datura oral | 70 | 90 | 510 | 150 | 900 | 1167/1500/8500/2500/15000 | 1.00 |
| `atropine` | smoked | Datura oral | 70 | 90 | 510 | 150 | 900 | 1167/1500/8500/2500/15000 | 1.00 |
| `steroids` | oral | game oral (game-defined) | 30 | 30 | 240 | 120 | 0 | 500/500/4000/2000/0 | 1.00 |

Gap rule for wiki rows with missing phases: a missing come-up is 0. Other missing phases share the rest of the wiki total equally. Those rows say "gaps filled".

### 4.4 Cross-tolerance groups

| Group | Members | Wiki basis |
|---|---|---|
| serotonergic_psychedelic | lsd, ald52, psilocybin, mescaline, lsa, 25b_nbome; mda receives half | LSD, LSA, psilocybin, mescaline pages: cross-tolerance with all psychedelics |
| serotonergic_psychedelic_receive_only | two_cb | 2C-B page: own slow clock, reports of partial cross-tolerance |
| opioid | opium, morphine, codeine, heroin, oxycodone, fentanyl, kratom | opioid pages: cross-tolerance with all opioids |
| benzodiazepine | diazepam, alprazolam | Diazepam page: cross-tolerance with all benzodiazepines |
| gabaergic_depressant | alcohol, kava; benzodiazepines receive half | Alcohol page |
| dopaminergic_stimulant | cocaine, methamphetamine, flakka, bath_salts, mdma, mda, pma | stimulant pages |
| dissociative | ketamine, pcp | Ketamine and PCP pages |
| deliriant | atropine | Datura page |
| cannabinoid | cannabis | Cannabis page |
| none | dmt, 5_meo_dmt, ayahuasca, salvia, nicotine, caffeine, steroids | DMT, ayahuasca, salvinorin A pages: no cross-tolerance |

### 4.5 Interactions

Risk levels follow the wiki interaction lists of both substances. The higher level wins.

| Level | Trigger | Consequence |
|---|---|---|
| Caution | both active at light or higher | `physical/nausea` +0.25 and `cognitive/anxiety` +0.25 in the effect frame. No damage. |
| Unsafe | both active at common or higher | nausea +0.5, Slowness I, vomiting chance once per minute. When either is strong or higher: 1 damage every 10 s of the pair's damage type. |
| Dangerous | both active at light or higher | blackout (3 s `cognitive/cognitive_disconnection` at 1.0) chance every 30 s, 1 damage every 5 s. At strong: 2 damage every 5 s. When the summed tier reaches heavy, damage continues until death, unless the pair drops below strong or an antidote clears one side. |

Damage type per pair: depressant + depressant: `respiratory_failure`. Stimulant + MAOI or serotonergic: `stroke`. Stimulant + stimulant: `heart_attack`. Anything else: `overdose`. Config `balancing.substances.interactionDamage` (true) and `lethalInteractions` (true).

| Pair (groups or substances) | Level | Wiki basis |
|---|---|---|
| alcohol x opioids | Dangerous | Alcohol, opioid pages |
| alcohol x benzodiazepines | Dangerous | Alcohol, Diazepam, Alprazolam |
| alcohol x ketamine | Dangerous | Alcohol, Ketamine |
| alcohol x pcp | Unsafe | Alcohol, PCP |
| alcohol x cocaine | Unsafe | Cocaine, Alcohol |
| alcohol x ayahuasca (MAOI) | Unsafe | MAOI page |
| alcohol x mdma, mda, methamphetamine | Caution | Alcohol, Methamphetamine |
| alcohol x cannabis | Caution | Alcohol |
| kava x alcohol, opioids, benzodiazepines | Unsafe | Kava: depressants template |
| opioids x benzodiazepines | Dangerous | opioid pages |
| opioids x ketamine | Dangerous | opioid pages, Ketamine |
| opioids x cocaine | Dangerous | Cocaine |
| opioids x other stimulants | Caution | opioid pages |
| opioids x pcp | Caution | opioid pages, PCP |
| opioids x ayahuasca (MAOI) | Caution | opioid pages |
| fentanyl x ayahuasca, mdma, mda, pma | Dangerous | Fentanyl (MAOIs, serotonin releasers) |
| benzodiazepines x ketamine, pcp | Dangerous | Diazepam, Alprazolam (dissociatives) |
| diazepam x stimulants | Dangerous | Diazepam |
| alprazolam x stimulants | Caution | Alprazolam |
| ketamine x stimulants | Caution | Ketamine |
| cocaine x methamphetamine | Dangerous | Cocaine, Methamphetamine |
| flakka or bath_salts x any other stimulant | Unsafe | α-PVP, MDPV |
| stimulants x each other (other pairs) | Caution | Cocaine, Caffeine |
| stimulants x ayahuasca (MAOI) | Dangerous | MAOI page |
| 5_meo_dmt x ayahuasca (MAOI) | Dangerous | MAOI page (5-MeO-xxT) |
| 5_meo_dmt x cocaine, methamphetamine | Unsafe | Cocaine, Methamphetamine |
| pcp x 5_meo_dmt, ayahuasca | Dangerous | PCP |
| pcp x mdma, cocaine, methamphetamine, benzodiazepines | Unsafe | PCP |
| pcp x caffeine | Caution | PCP |
| 25b_nbome x cocaine, methamphetamine | Unsafe | 25B-NBOMe |
| 25b_nbome x flakka | Dangerous | α-PVP |
| 25b_nbome x caffeine, cannabis, mdma, ayahuasca | Caution | 25B-NBOMe |
| lsd or ald52 x atropine (deliriant) | Unsafe | LSD |
| psychedelics x stimulants | Caution | LSD, psilocybin, mescaline, DMT, 2C-B |
| psychedelics x cannabis | Caution | Cannabis, LSD |
| mescaline x ayahuasca (MAOI) | Caution | Mescaline |
| caffeine x 25b_nbome, pcp, mdma, cocaine | Caution | Caffeine |
| ayahuasca x mdma, mda, pma, cocaine, methamphetamine, flakka, bath_salts | Dangerous | MAOI page |

Pairs not listed have no interaction (nicotine, salvia, steroids have none). Wiki entries for real substances that are not in the game (lithium, tramadol, DXM, SSRIs, grapefruit) are dropped.

### 4.6 Overdose

A substance overdoses when its effective units reach its overdose line. Damage repeats every 5 s until the units fall below the line. Config `balancing.substances.overdose` (true).

| Substances | Line (units) | Damage type | Extra |
|---|---|---|---|
| opium, morphine, codeine, heroin, oxycodone, kratom | 15 | `respiratory_failure` | air drains on land (`physical/respiratory_depression` at 1.0) |
| fentanyl | 12 | `respiratory_failure` | one snort (heavy, 10) plus anything more crosses the line |
| diazepam, alprazolam | 18 | `respiratory_failure` | sleeping at heavy depressant tier deals `in_sleep` |
| alcohol | 15 | `alcohol_poisoning` | vomiting from nausea intensity 0.5 |
| cocaine, methamphetamine, flakka, bath_salts, caffeine | 15 | `heart_attack` | |
| mdma, mda | 15 | `kidney_failure` | |
| pma | 10 | `heart_failure` | PMA is the riskiest MDMA-like substance on the wiki |
| 25b_nbome | 12 | `heart_failure` | `physical/seizure` at heavy (decided, judgment call 25: no-flash collapse event; also methamphetamine, flakka, mdma, mda, pma and atropine at heavy) |
| atropine | 12 | `heart_failure` | |
| nicotine, kava, ketamine, pcp, salvia, steroids, classic psychedelics (R24) | none | none | heavy tier gives the strongest effects, bad-trip effects and blackout risk only. No damage. |

### 4.7 Antidotes and counterfeit pills

- `naloxone` (inject): sets every opioid to 0 units, then 600 ticks of `physical/nausea` and `cognitive/anxiety` at 0.6 (withdrawal). It does not change tolerance.
- `furosemide` (inject): removes the oral doses still waiting in the stomach (the `Stomach` queue), so they never start. Active doses are not changed.
- `perc_30`: a pill. Pharmacy and Dr. Fleur pills are genuine oxycodone (common). Dealer-sold pills carry the hidden component `orangesunshine:pill_contents` = `unknown`, rolled at use against config `counterfeitLaceChance` (default 0.3). Pills pressed from `pill_binder + fentanyl_powder` carry `fentanyl`. A laced pill adds oxycodone (common) and fentanyl (strong). After the use the action bar says `That PERC-30 was not what it seemed`, and the rest of that stack gains the tooltip line `Contents: fentanyl` (component `pill_contents_known`). Before the first use, laced and genuine pills have the same name, texture and tooltip.

### 4.8 Game-only states (no substance file)

| State | Source | Behaviour |
|---|---|---|
| `sugar` | `jolly_rancher` | existing CaffeineDrug channels at low strength |
| `warmth` | hot drinks (fluid temperature attribute) | existing bloom and saturation |
| `sleep_deprivation` | game rule `orangesunshine:do_sleep_deprivation` | existing |
| `power`, `zero` | reality rift and rift jar | existing Psychedelicraft behaviour |
| `harmonium` | `harmonium` | existing |

These keep their current code. They emit intensities through the same `EffectFrame` so Plan 4 renders them.

### 4.9 Effects per substance

Every effect on each substance's PsychonautWiki page, as effect ids without the `orangesunshine:` prefix. Marks: † closest equivalent (the library maps the effect to another module as an alias), ‡ after-effect phase only. Omitted effects are listed with the reason code from 4.10. Start tiers come from 4.10. Default weight is 1.0. The substance JSON may tune weights. `physical/seizure` is listed as a module only for the seven trigger substances of judgment call 25. The classic psychedelics keep it in their omitted list (R24).

**Visual tier rule (owner decisions P4-R10, P4-R11).** The visual lists below follow the documentation of each substance, as the R2 audit read it. A visual module starts at the tier where the documentation says it can occur. A dose range on the substance page gives its first tier. "Higher", "high" or "large doses" gives strong. "Heavy", "heavier" or "extremely high" gives heavy. An effect page that names the substance with a dose can lower a start tier, because it shows that the effect occurs at that dose. It never raises one. A line such as "most commonly induced under moderate dosages" says where an effect is most common and not where it starts. A page without a qualifier does not move a tier either. In both cases the entry keeps the tier it already had. A module that the documentation lists for a substance, and that the file lacked, is added at the audit tier. The audit is `.superpowers/research/substance-visual-audit.md`. The four A1 modules follow the separate rule in "A1 modules" below.

**Breakthrough (owner decisions P4-R5, P4-R6).** The optional substance-file field `breakthrough` names one of six styles (`dmt`, `5_meo_dmt`, `ayahuasca`, `ketamine`, `salvia`, `pcp`). Only the six substances of the same name carry it. At the heavy tier only, the substance writes `visual/breakthrough`. Stacking is the way to reach heavy for ayahuasca, salvia, ketamine and PCP. The look is in `docs/effect-library.md` section 4.3.

**cannabis** (Cannabis)

- visual: `visual/colour_enhancement`, `visual/visual_acuity_suppression`, `visual/brightness_alteration`, `visual/pattern_recognition_enhancement`†, `visual/tracers`, `visual/geometry`, `visual/internal_hallucination`, `visual/peripheral_information_misinterpretation`, `visual/visual_disconnection`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`
- physical: `physical/sedation`, `physical/appetite_enhancement`, `physical/appetite_suppression`, `physical/changes_in_felt_gravity`, `physical/increased_heart_rate`, `physical/dizziness`, `physical/increased_perspiration`, `physical/motor_control_loss`, `physical/muscle_spasms`†, `physical/nausea`, `physical/pain_relief`, `physical/perception_of_bodily_lightness`, `physical/perception_of_bodily_heaviness`, `physical/physical_euphoria`
- cognitive: `cognitive/synaesthesia`, `cognitive/anxiety`†, `cognitive/delusion`†, `cognitive/feelings_of_impending_doom`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/paranoia`†, `cognitive/psychosis`†, `cognitive/sleepiness`†, `cognitive/thought_deceleration`†, `cognitive/time_distortion`
- omitted: `physical/spontaneous_bodily_sensations`, `physical/gustatory_enhancement`, `physical/bronchodilation`, `physical/decreased_blood_pressure`, `physical/dehydration`, `physical/dry_mouth`, `physical/insomnia`, `physical/muscle_relaxation`, `physical/nausea_suppression`, `physical/seizure_suppression`, `physical/tactile_enhancement`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/depersonalization`, `cognitive/derealization`, `cognitive/focus_suppression`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/increased_sense_of_humor`, `cognitive/laughter_fits`, `cognitive/motivation_suppression`, `physical/bodily_pressures`, `physical/red_eye`, `physical/vasodilation`, `cognitive/analysis_enhancement`, `cognitive/analysis_suppression`, `cognitive/conceptual_thinking`, `cognitive/creativity_enhancement`, `cognitive/dream_suppression`, `cognitive/decreased_libido`, `cognitive/increased_libido`, `cognitive/emotion_enhancement`, `cognitive/mindfulness`, `cognitive/novelty_enhancement`, `cognitive/personal_meaning_enhancement`, `cognitive/suggestibility_enhancement`, `cognitive/thought_connectivity`

**nicotine** (Nicotine)

- physical: `physical/stimulation`, `physical/sedation`, `physical/dizziness`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/nausea`, `physical/physical_euphoria`, `physical/appetite_suppression`, `physical/pupil_constriction`†
- cognitive: `cognitive/anxiety`†, `cognitive/dream_potentiation`†, `cognitive/increased_music_appreciation`, `cognitive/thought_acceleration`†, `cognitive/wakefulness`†
- omitted: `physical/abnormal_heartbeat`, `physical/increased_blood_pressure`, `physical/dry_mouth`, `physical/vasoconstriction`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `cognitive/cognitive_euphoria`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_enhancement`, `cognitive/motivation_enhancement`, `physical/increased_salivation`, `cognitive/increased_libido`, `cognitive/memory_enhancement`

**cocaine** (Cocaine)

- auditory: `auditory/ringing_in_ears`
- physical: `physical/stimulation`, `physical/physical_euphoria`, `physical/increased_heart_rate`, `physical/appetite_suppression`, `physical/increased_bodily_temperature`, `physical/increased_perspiration`, `physical/pain_relief`, `physical/pupil_dilation`, `physical/respiratory_depression`‡
- cognitive: `cognitive/anxiety`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/thought_acceleration`†, `cognitive/time_distortion`, `cognitive/wakefulness`†, `cognitive/thought_deceleration`†‡
- omitted: `physical/abnormal_heartbeat`, `physical/neurotoxicity`, `physical/increased_blood_pressure`, `physical/bodily_control_enhancement`, `physical/bronchodilation`, `physical/dehydration`, `physical/mouth_numbing`, `physical/tactile_hallucination`, `physical/teeth_grinding`, `physical/vasoconstriction`, `physical/headaches`‡, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `cognitive/cognitive_euphoria`, `cognitive/focus_enhancement`, `cognitive/irritability`, `cognitive/mania`, `cognitive/motivation_enhancement`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `cognitive/motivation_suppression`‡, `physical/frequent_urination`, `physical/bowel_movements`, `physical/temporary_erectile_dysfunction`, `cognitive/analysis_enhancement`, `cognitive/disinhibition`, `cognitive/ego_inflation`, `cognitive/increased_libido`, `cognitive/memory_enhancement`, `cognitive/suggestibility_suppression`, `cognitive/thought_organization`

**lsd** (LSD)

- visual: `visual/visual_acuity_enhancement`, `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/magnification`, `visual/visual_drifting`, `visual/colour_shifting`, `visual/tracers`, `visual/after_images`, `visual/depth_perception_distortions`, `visual/environmental_patterning`, `visual/perspective_distortions`, `visual/recursion`, `visual/symmetrical_texture_repetition`, `visual/scenery_slicing`, `visual/geometry`, `visual/transformations`, `visual/machinescapes`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/scenarios_and_plots`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/colour_replacement`, `visual/diffraction`, `visual/frame_rate_enhancement`, `visual/pattern_recognition_suppression`†, `visual/unspeakable_horrors`†, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/physical_euphoria`, `physical/perception_of_bodily_lightness`, `physical/pain_relief`, `physical/temperature_regulation_suppression`, `physical/increased_bodily_temperature`, `physical/nausea`, `physical/stamina_enhancement`†, `physical/appetite_suppression`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/pupil_dilation`
- cognitive: `cognitive/synaesthesia`, `cognitive/anxiety`†, `cognitive/paranoia`†, `cognitive/delusion`†, `cognitive/deja_vu`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/thought_acceleration`†, `cognitive/thought_loops`, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `visual/frame_rate_enhancement`, `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/changes_in_felt_bodily_form`, `physical/bodily_control_enhancement`, `physical/dehydration`, `physical/increased_blood_pressure`, `physical/excessive_yawning`, `physical/seizure`, `physical/teeth_grinding`, `physical/vasoconstriction`, `cognitive/cognitive_euphoria`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/increased_sense_of_humor`, `cognitive/laughter_fits`, `cognitive/motivation_enhancement`, `cognitive/addiction_suppression`, `physical/neurogenesis`, `physical/difficulty_urinating`, `physical/increased_salivation`, `cognitive/analysis_enhancement`, `cognitive/conceptual_thinking`, `cognitive/euthymia`, `cognitive/introspection`, `cognitive/personal_bias_suppression`, `cognitive/creativity_enhancement`, `cognitive/novelty_enhancement`, `cognitive/personal_meaning_enhancement`, `cognitive/emotion_enhancement`, `cognitive/increased_libido`, `cognitive/multiple_thought_streams`, `cognitive/ego_replacement`, `cognitive/personality_regression`, `cognitive/simultaneous_emotions`, `cognitive/suggestibility_enhancement`, `cognitive/thought_connectivity`, `cognitive/existential_self_realization`, `cognitive/spirituality_enhancement`, `cognitive/unity_and_interconnectedness`

**ald52** (ALD-52)

- visual: `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/visual_drifting`, `visual/colour_shifting`, `visual/depth_perception_distortions`, `visual/perspective_distortions`, `visual/symmetrical_texture_repetition`, `visual/tracers`, `visual/geometry`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/scenarios_and_plots`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/physical_euphoria`, `physical/perception_of_bodily_lightness`, `physical/nausea`, `physical/stamina_enhancement`†, `physical/appetite_suppression`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/pupil_dilation`
- cognitive: `cognitive/synaesthesia`, `cognitive/anxiety`†, `cognitive/paranoia`†, `cognitive/delusion`†, `cognitive/deja_vu`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/thought_acceleration`†, `cognitive/thought_disorganization`†, `cognitive/thought_loops`, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/changes_in_felt_bodily_form`, `physical/bodily_control_enhancement`, `physical/increased_blood_pressure`, `physical/excessive_yawning`, `physical/seizure`, `cognitive/cognitive_euphoria`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/laughter_fits`, `physical/difficulty_urinating`, `physical/increased_salivation`, `cognitive/analysis_enhancement`, `cognitive/conceptual_thinking`, `cognitive/creativity_enhancement`, `cognitive/ego_replacement`, `cognitive/emotion_enhancement`, `cognitive/increased_libido`, `cognitive/multiple_thought_streams`, `cognitive/novelty_enhancement`, `cognitive/personal_bias_suppression`, `cognitive/personal_meaning_enhancement`, `cognitive/personality_regression`, `cognitive/simultaneous_emotions`, `cognitive/suggestibility_enhancement`, `cognitive/spirituality_enhancement`, `cognitive/existential_self_realization`, `cognitive/unity_and_interconnectedness`

**psilocybin** (Psilocybin mushrooms)

- visual: `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/visual_drifting`, `visual/colour_shifting`, `visual/colour_tinting`, `visual/visual_haze`, `visual/diffraction`, `visual/tracers`, `visual/after_images`, `visual/symmetrical_texture_repetition`, `visual/perspective_distortions`, `visual/depth_perception_distortions`, `visual/recursion`, `visual/environmental_orbism`, `visual/scenery_slicing`, `visual/geometry`, `visual/machinescapes`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/scenarios_and_plots`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/colour_replacement`, `visual/environmental_patterning`, `visual/magnification`, `visual/pattern_recognition_suppression`†, `visual/unspeakable_horrors`†, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/sedation`, `physical/perception_of_bodily_heaviness`, `physical/pain_relief`, `physical/nausea`, `physical/changes_in_felt_gravity`, `physical/muscle_contractions`†, `physical/pupil_dilation`
- cognitive: `cognitive/synaesthesia`, `cognitive/language_suppression`, `cognitive/feelings_of_impending_doom`†, `cognitive/autonomous_voice_communication`†, `cognitive/thought_deceleration`†, `cognitive/thought_loops`, `cognitive/confusion`†, `cognitive/delusion`†, `cognitive/deja_vu`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/time_distortion`
- omitted: `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/changes_in_felt_bodily_form`, `physical/excessive_yawning`, `physical/watery_eyes`, `physical/brain_zaps`, `physical/seizure`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/enhancement_and_suppression_cycles`, `cognitive/cognitive_euphoria`, `cognitive/immersion_enhancement`, `cognitive/addiction_suppression`, `physical/neurogenesis`, `physical/frequent_urination`, `physical/olfactory_hallucination`, `physical/runny_nose`, `physical/increased_salivation`, `cognitive/emotion_enhancement`, `cognitive/euthymia`, `cognitive/analysis_enhancement`, `cognitive/suggestibility_enhancement`, `cognitive/conceptual_thinking`, `cognitive/thought_connectivity`, `cognitive/thought_organization`, `cognitive/novelty_enhancement`, `cognitive/creativity_enhancement`, `cognitive/memory_enhancement`, `cognitive/mindfulness`, `cognitive/simultaneous_emotions`, `cognitive/personal_bias_suppression`, `cognitive/ego_replacement`, `cognitive/personality_regression`, `cognitive/catharsis`, `cognitive/rejuvenation`, `cognitive/spirituality_enhancement`, `cognitive/existential_self_realization`, `cognitive/unity_and_interconnectedness`

**mescaline** (Mescaline)

- visual: `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/visual_drifting`, `visual/after_images`, `visual/colour_shifting`, `visual/recursion`, `visual/scenery_slicing`, `visual/symmetrical_texture_repetition`, `visual/tracers`, `visual/geometry`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/scenarios_and_plots`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/colour_replacement`, `visual/depth_perception_distortions`, `visual/diffraction`, `visual/environmental_patterning`, `visual/magnification`, `visual/pattern_recognition_suppression`†, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/physical_euphoria`, `physical/nausea`, `physical/appetite_suppression`, `physical/stamina_enhancement`†, `physical/increased_heart_rate`, `physical/muscle_contractions`†, `physical/pupil_dilation`
- cognitive: `cognitive/synaesthesia`, `cognitive/delusion`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/autonomous_voice_communication`†, `cognitive/thought_acceleration`†, `cognitive/thought_loops`, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/bodily_control_enhancement`, `physical/seizure`, `cognitive/cognitive_euphoria`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/motivation_enhancement`, `physical/increased_salivation`, `physical/olfactory_enhancement`, `physical/frequent_urination`, `cognitive/increased_libido`, `cognitive/analysis_enhancement`, `cognitive/conceptual_thinking`, `cognitive/creativity_enhancement`, `cognitive/emotion_enhancement`, `cognitive/euthymia`, `cognitive/novelty_enhancement`, `cognitive/personal_bias_suppression`, `cognitive/personal_meaning_enhancement`, `cognitive/suggestibility_enhancement`, `cognitive/thought_connectivity`, `cognitive/spirituality_enhancement`, `cognitive/existential_self_realization`, `cognitive/unity_and_interconnectedness`

**lsa** (LSA)

- visual: `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/depth_perception_distortions`, `visual/visual_drifting`, `visual/colour_shifting`, `visual/tracers`, `visual/scenery_slicing`, `visual/symmetrical_texture_repetition`, `visual/geometry`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/peripheral_information_misinterpretation`, `visual/scenarios_and_plots`†, `visual/frame_rate_enhancement`, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/sedation`, `physical/perception_of_bodily_heaviness`, `physical/physical_euphoria`, `physical/motor_control_loss`, `physical/temperature_regulation_suppression`, `physical/nausea`, `physical/increased_heart_rate`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/dizziness`, `physical/appetite_suppression`, `physical/pupil_dilation`, `physical/photophobia`†, `physical/increased_perspiration`
- cognitive: `cognitive/anxiety`†, `cognitive/deja_vu`†, `cognitive/delusion`†, `cognitive/increased_music_appreciation`, `cognitive/language_suppression`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/autonomous_voice_communication`†, `cognitive/thought_acceleration`†, `cognitive/thought_loops`, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `visual/frame_rate_enhancement`, `physical/spontaneous_bodily_sensations`, `physical/vasoconstriction`, `physical/increased_blood_pressure`, `physical/decreased_blood_pressure`, `physical/muscle_relaxation`, `physical/dehydration`, `physical/headaches`, `physical/gustatory_enhancement`, `physical/excessive_yawning`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/immersion_enhancement`, `cognitive/increased_sense_of_humor`, `cognitive/laughter_fits`, `physical/orgasm_suppression`, `physical/difficulty_urinating`, `cognitive/analysis_enhancement`, `cognitive/conceptual_thinking`, `cognitive/emotion_enhancement`, `cognitive/mindfulness`, `cognitive/novelty_enhancement`, `cognitive/rejuvenation`, `cognitive/thought_connectivity`, `cognitive/spirituality_enhancement`, `cognitive/existential_self_realization`, `cognitive/unity_and_interconnectedness`

**two_cb** (2C-B)

- visual: `visual/colour_enhancement`, `visual/magnification`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/visual_drifting`, `visual/after_images`, `visual/colour_shifting`, `visual/depth_perception_distortions`, `visual/recursion`, `visual/scenery_slicing`, `visual/symmetrical_texture_repetition`, `visual/tracers`, `visual/geometry`, `visual/transformations`, `visual/machinescapes`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/peripheral_information_misinterpretation`, `visual/scenarios_and_plots`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/nausea`, `physical/appetite_suppression`, `physical/increased_bodily_temperature`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/pupil_dilation`
- cognitive: `cognitive/synaesthesia`, `cognitive/anxiety`†, `cognitive/paranoia`†, `cognitive/delusion`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/thought_acceleration`†, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/bodily_control_enhancement`, `physical/increased_blood_pressure`, `physical/dehydration`, `physical/tactile_enhancement`, `physical/teeth_grinding`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/immersion_enhancement`, `cognitive/increased_sense_of_humor`, `cognitive/laughter_fits`, `cognitive/analysis_enhancement`, `cognitive/conceptual_thinking`, `cognitive/creativity_enhancement`, `cognitive/emotion_enhancement`, `cognitive/novelty_enhancement`, `cognitive/increased_libido`, `cognitive/personal_bias_suppression`, `cognitive/rejuvenation`, `cognitive/thought_connectivity`, `cognitive/existential_self_realization`, `cognitive/spirituality_enhancement`, `cognitive/unity_and_interconnectedness`

**25b_nbome** (25B-NBOMe)

- visual: `visual/visual_acuity_enhancement`, `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_drifting`, `visual/tracers`, `visual/after_images`, `visual/symmetrical_texture_repetition`, `visual/colour_shifting`, `visual/scenery_slicing`, `visual/geometry`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/perspective_hallucinations`, `visual/scenarios_and_plots`†, `visual/settings_sceneries_and_landscapes`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/perception_of_bodily_lightness`, `physical/nausea`, `physical/increased_heart_rate`, `physical/pupil_dilation`, `physical/seizure`
- cognitive: `cognitive/thought_acceleration`†, `cognitive/wakefulness`†, `cognitive/time_distortion`, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†
- omitted: `physical/mouth_numbing`, `physical/spontaneous_bodily_sensations`, `physical/vasoconstriction`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/immersion_enhancement`, `cognitive/analysis_enhancement`, `cognitive/novelty_enhancement`, `cognitive/conceptual_thinking`, `cognitive/thought_connectivity`, `cognitive/emotion_enhancement`, `cognitive/personal_bias_suppression`, `cognitive/increased_libido`

**dmt** (DMT), `breakthrough: dmt`

- visual: `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/magnification`, `visual/visual_drifting`, `visual/colour_replacement`, `visual/colour_shifting`, `visual/colour_tinting`, `visual/after_images`, `visual/recursion`, `visual/scenery_slicing`, `visual/symmetrical_texture_repetition`, `visual/environmental_patterning`, `visual/geometry`, `visual/machinescapes`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/scenarios_and_plots`†, `visual/tracers`, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/increased_heart_rate`, `physical/pupil_dilation`, `physical/temperature_regulation_suppression`, `physical/physical_euphoria`, `physical/changes_in_felt_gravity`, `physical/nausea`
- cognitive: `cognitive/synaesthesia`, `cognitive/anxiety`†, `cognitive/feelings_of_impending_doom`†, `cognitive/deja_vu`†, `cognitive/delusion`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/autonomous_voice_communication`†, `cognitive/thought_acceleration`†, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/changes_in_felt_bodily_form`, `physical/increased_blood_pressure`, `physical/physical_autonomy`, `physical/spatial_disorientation`, `physical/spontaneous_bodily_sensations`, `physical/seizure`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/immersion_enhancement`, `cognitive/cognitive_euphoria`, `cognitive/near_death_experience`, `physical/neurogenesis`, `physical/neuroplasticity`, `cognitive/increased_libido`, `cognitive/ego_replacement`, `cognitive/emotion_enhancement`, `cognitive/euthymia`, `cognitive/catharsis`, `cognitive/analysis_enhancement`, `cognitive/creativity_enhancement`, `cognitive/memory_formation_enhancement`, `cognitive/mindfulness`, `cognitive/multiple_thought_streams`, `cognitive/novelty_enhancement`, `cognitive/personal_bias_suppression`, `cognitive/suggestibility_enhancement`, `cognitive/rejuvenation`, `cognitive/decreased_libido`, `cognitive/conceptual_thinking`, `cognitive/thought_connectivity`, `cognitive/thought_organization`, `cognitive/spirituality_enhancement`, `cognitive/existential_self_realization`, `cognitive/feelings_of_eternalism`, `cognitive/feelings_of_self_design`, `cognitive/unity_and_interconnectedness`, `cognitive/perceived_exposure_to_inner_mechanics_of_consciousness`

**5_meo_dmt** (5-MeO-DMT), `breakthrough: 5_meo_dmt`

- visual: `visual/visual_acuity_enhancement`, `visual/visual_acuity_suppression`, `visual/visual_drifting`, `visual/colour_shifting`, `visual/environmental_orbism`, `visual/recursion`, `visual/geometry`, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/physical_euphoria`, `physical/perception_of_bodily_heaviness`, `physical/changes_in_felt_gravity`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/muscle_tremors`†, `physical/motor_control_loss`, `physical/respiratory_depression`, `physical/nausea`, `physical/pupil_dilation`, `physical/temperature_regulation_suppression`
- cognitive: `cognitive/amnesia`†, `cognitive/anxiety`†, `cognitive/confusion`†, `cognitive/delusion`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/autonomous_voice_communication`†, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/bodily_control_enhancement`, `physical/changes_in_felt_bodily_form`, `physical/physical_autonomy`, `physical/spatial_disorientation`, `cognitive/addiction_suppression`, `physical/bodily_pressures`, `physical/skin_flushing`, `cognitive/analysis_enhancement`, `cognitive/conceptual_thinking`, `cognitive/catharsis`, `cognitive/emotion_enhancement`, `cognitive/mindfulness`, `cognitive/rejuvenation`, `cognitive/thought_connectivity`, `cognitive/feelings_of_eternalism`, `cognitive/feelings_of_self_design`, `cognitive/feelings_of_predeterminism`, `cognitive/unity_and_interconnectedness`, `cognitive/perceived_exposure_to_inner_mechanics_of_consciousness`

**ayahuasca** (Ayahuasca), `breakthrough: ayahuasca`

- visual: `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/visual_acuity_enhancement`, `visual/magnification`, `visual/visual_drifting`, `visual/tracers`, `visual/after_images`, `visual/colour_shifting`, `visual/colour_tinting`, `visual/scenery_slicing`, `visual/symmetrical_texture_repetition`, `visual/geometry`, `visual/machinescapes`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/scenarios_and_plots`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/sedation`, `physical/perception_of_bodily_heaviness`, `physical/perception_of_bodily_lightness`, `physical/physical_euphoria`, `physical/nausea`, `physical/motor_control_loss`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/appetite_suppression`, `physical/pupil_dilation`
- cognitive: `cognitive/synaesthesia`, `cognitive/language_suppression`, `cognitive/delusion`†, `cognitive/deja_vu`†, `cognitive/autonomous_voice_communication`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/ego_death`†, `cognitive/thought_acceleration`†, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/changes_in_felt_bodily_form`, `physical/muscle_relaxation`, `physical/muscle_tension`, `physical/physical_autonomy`, `physical/sudden_loss_of_consciousness_when_walking`, `physical/stomach_cramps`, `physical/dehydration`, `cognitive/addiction_suppression`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/enhancement_and_suppression_cycles`, `cognitive/immersion_enhancement`, `cognitive/increased_sense_of_humor`, `cognitive/laughter_fits`, `physical/diarrhea`, `cognitive/mindfulness`, `cognitive/analysis_enhancement`, `cognitive/catharsis`, `cognitive/conceptual_thinking`, `cognitive/creativity_enhancement`, `cognitive/ego_replacement`, `cognitive/personality_regression`, `cognitive/emotion_enhancement`, `cognitive/euthymia`, `cognitive/decreased_libido`, `cognitive/personal_meaning_enhancement`, `cognitive/novelty_enhancement`, `cognitive/personal_bias_suppression`, `cognitive/suggestibility_enhancement`, `cognitive/rejuvenation`, `cognitive/multiple_thought_streams`, `cognitive/thought_connectivity`, `cognitive/thought_organization`, `cognitive/existential_self_realization`, `cognitive/spirituality_enhancement`, `cognitive/feelings_of_self_design`, `cognitive/feelings_of_eternalism`, `cognitive/feelings_of_interdependent_opposites`, `cognitive/unity_and_interconnectedness`, `cognitive/perceived_exposure_to_inner_mechanics_of_consciousness`

**salvia** (Salvinorin A), `breakthrough: salvia`

- visual: `visual/depth_perception_distortions`, `visual/visual_drifting`, `visual/perspective_distortions`, `visual/environmental_cubism`, `visual/scenery_slicing`, `visual/visual_disconnection`, `visual/geometry`, `visual/machinescapes`, `visual/transformations`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/scenarios_and_plots`†, `visual/settings_sceneries_and_landscapes`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/sedation`, `physical/changes_in_felt_gravity`, `physical/motor_control_loss`, `physical/pain_relief`
- cognitive: `cognitive/synaesthesia`, `cognitive/anxiety`†, `cognitive/amnesia`†, `cognitive/confusion`†, `cognitive/delusion`†, `cognitive/feelings_of_impending_doom`†, `cognitive/increased_music_appreciation`, `cognitive/language_suppression`, `cognitive/memory_suppression`, `cognitive/thought_deceleration`†, `cognitive/time_distortion`
- omitted: `physical/changes_in_felt_bodily_form`, `physical/spontaneous_bodily_sensations`, `physical/spatial_disorientation`, `cognitive/cognitive_dysphoria`, `cognitive/depersonalization`, `cognitive/laughter_fits`, `cognitive/near_death_experience`, `cognitive/ego_replacement`, `cognitive/analysis_suppression`, `cognitive/spirituality_enhancement`, `cognitive/unity_and_interconnectedness`

**opium** (Opium)

- visual: `visual/internal_hallucination`
- physical: `physical/pain_relief`, `physical/physical_euphoria`, `physical/respiratory_depression`, `physical/sedation`, `physical/stimulation`, `physical/nausea`, `physical/pupil_constriction`†, `physical/appetite_suppression`, `physical/increased_perspiration`
- cognitive: `cognitive/dream_potentiation`†, `cognitive/increased_music_appreciation`
- omitted: `physical/itchiness`, `physical/stomach_cramps`, `cognitive/cognitive_euphoria`, `cognitive/cognitive_dysphoria`, `cognitive/anxiety_suppression`, `cognitive/irritability`, `cognitive/compulsive_redosing`, `physical/constipation`, `physical/cough_suppression`, `cognitive/decreased_libido`, `cognitive/increased_libido`, `physical/difficulty_urinating`, `physical/orgasm_suppression`, `physical/skin_flushing`, `cognitive/ego_inflation`

**morphine** (Morphine)

- visual: `visual/double_vision`, `visual/internal_hallucination`
- physical: `physical/sedation`, `physical/physical_euphoria`, `physical/nausea`, `physical/pain_relief`, `physical/pupil_constriction`†, `physical/respiratory_depression`, `physical/appetite_suppression`
- cognitive: `cognitive/thought_deceleration`†, `cognitive/dream_potentiation`†
- omitted: `physical/muscle_relaxation`, `physical/itchiness`, `cognitive/cognitive_euphoria`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `cognitive/irritability`, `physical/constipation`, `physical/cough_suppression`, `cognitive/decreased_libido`, `physical/difficulty_urinating`, `physical/skin_flushing`, `physical/orgasm_suppression`

**codeine** (Codeine)

- visual: `visual/double_vision`, `visual/internal_hallucination`
- physical: `physical/pain_relief`, `physical/physical_euphoria`, `physical/respiratory_depression`, `physical/sedation`, `physical/appetite_suppression`, `physical/nausea`, `physical/pupil_constriction`†
- cognitive: `cognitive/thought_deceleration`†, `cognitive/dream_potentiation`†, `cognitive/sleepiness`†
- omitted: `physical/itchiness`, `cognitive/cognitive_euphoria`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `physical/constipation`, `physical/cough_suppression`, `cognitive/decreased_libido`, `physical/difficulty_urinating`, `physical/orgasm_suppression`

**heroin** (Heroin)

- visual: `visual/double_vision`, `visual/internal_hallucination`
- auditory: `auditory/auditory_suppression`, `auditory/auditory_distortion`
- physical: `physical/sedation`, `physical/physical_euphoria`, `physical/pain_relief`, `physical/respiratory_depression`, `physical/appetite_suppression`, `physical/increased_perspiration`, `physical/nausea`, `physical/pupil_constriction`†
- cognitive: `cognitive/dream_potentiation`†
- omitted: `physical/dehydration`, `physical/decreased_heart_rate`, `physical/itchiness`, `cognitive/cognitive_euphoria`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `physical/constipation`, `physical/cough_suppression`, `cognitive/decreased_libido`, `physical/difficulty_urinating`, `physical/orgasm_suppression`

**oxycodone** (Oxycodone)

- visual: `visual/internal_hallucination`
- physical: `physical/pain_relief`, `physical/physical_euphoria`, `physical/respiratory_depression`, `physical/sedation`, `physical/nausea`, `physical/pupil_constriction`†, `physical/appetite_suppression`, `physical/increased_perspiration`
- cognitive: `cognitive/dream_potentiation`†, `cognitive/increased_music_appreciation`
- omitted: `physical/itchiness`, `physical/stomach_cramps`, `cognitive/cognitive_euphoria`, `cognitive/anxiety_suppression`, `cognitive/irritability`, `cognitive/compulsive_redosing`, `physical/constipation`, `physical/cough_suppression`, `cognitive/decreased_libido`, `physical/difficulty_urinating`, `physical/orgasm_suppression`, `physical/skin_flushing`, `cognitive/ego_inflation`

**fentanyl** (Fentanyl)

- visual: `visual/double_vision`
- physical: `physical/sedation`, `physical/pain_relief`, `physical/physical_euphoria`, `physical/respiratory_depression`, `physical/pupil_constriction`†, `physical/increased_perspiration`, `physical/appetite_suppression`
- cognitive: `cognitive/dream_potentiation`†
- omitted: `physical/itchiness`, `physical/decreased_blood_pressure`, `cognitive/cognitive_euphoria`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `physical/constipation`, `physical/cough_suppression`, `cognitive/decreased_libido`, `physical/difficulty_urinating`, `physical/orgasm_suppression`

**kratom** (Kratom)

- visual: `visual/visual_disconnection`, `visual/double_vision`, `visual/visual_acuity_suppression`, `visual/internal_hallucination`
- physical: `physical/stimulation`, `physical/sedation`, `physical/physical_euphoria`, `physical/pain_relief`, `physical/nausea`, `physical/increased_perspiration`, `physical/appetite_suppression`, `physical/dizziness`, `physical/pupil_constriction`†
- cognitive: `cognitive/dream_potentiation`†, `cognitive/increased_music_appreciation`, `cognitive/sleepiness`†, `cognitive/thought_acceleration`†, `cognitive/thought_deceleration`†, `cognitive/time_distortion`
- omitted: `physical/itchiness`, `physical/stomach_cramps`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_enhancement`, `cognitive/motivation_enhancement`, `cognitive/irritability`, `physical/cough_suppression`, `physical/constipation`, `physical/body_odor_alteration`, `cognitive/decreased_libido`, `physical/difficulty_urinating`, `physical/orgasm_suppression`

**alcohol** (Alcohol)

- visual: `visual/visual_acuity_suppression`, `visual/double_vision`, `visual/pattern_recognition_suppression`†, `visual/after_images`
- auditory: `auditory/auditory_suppression`, `auditory/auditory_enhancement`
- physical: `physical/sedation`, `physical/stimulation`, `physical/pain_relief`, `physical/physical_euphoria`, `physical/appetite_enhancement`, `physical/motor_control_loss`, `physical/increased_perspiration`, `physical/nausea`, `physical/dizziness`, `physical/temperature_regulation_suppression`, `physical/increased_bodily_temperature`, `physical/respiratory_depression`, `physical/appetite_suppression`‡, `physical/physical_fatigue`†‡
- cognitive: `cognitive/delusion`†, `cognitive/increased_music_appreciation`, `cognitive/language_suppression`, `cognitive/memory_suppression`, `cognitive/amnesia`†, `cognitive/sleepiness`†, `cognitive/thought_deceleration`†, `cognitive/thought_disorganization`†, `cognitive/anxiety`†‡
- omitted: `physical/neurotoxicity`, `physical/muscle_relaxation`, `physical/increased_blood_pressure`, `physical/dehydration`, `physical/headaches`, `physical/decreased_bodily_temperature`, `physical/tactile_suppression`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/compulsive_redosing`, `cognitive/depression`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_suppression`, `cognitive/information_processing_suppression`, `cognitive/irritability`, `physical/delirium_tremens`‡, `cognitive/cognitive_fatigue`‡, `physical/sleep_paralysis`‡, `physical/body_odor_alteration`, `physical/difficulty_urinating`, `physical/frequent_urination`, `physical/skin_flushing`, `physical/temporary_erectile_dysfunction`, `cognitive/analysis_suppression`, `cognitive/disinhibition`, `cognitive/creativity_suppression`, `cognitive/ego_inflation`, `cognitive/emotion_enhancement`, `cognitive/increased_libido`, `cognitive/suggestibility_suppression`

**kava** (Kava)

- visual: `visual/colour_enhancement`, `visual/vibrating_vision`, `visual/after_images`, `visual/visual_haze`
- physical: `physical/motor_control_loss`, `physical/sedation`, `physical/pain_relief`, `physical/perception_of_bodily_heaviness`, `physical/physical_euphoria`, `physical/dizziness`
- cognitive: `cognitive/dream_potentiation`†, `cognitive/increased_music_appreciation`
- omitted: `physical/spontaneous_bodily_sensations`, `physical/mouth_numbing`, `physical/muscle_relaxation`, `physical/headaches`, `physical/spatial_disorientation`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/addiction_suppression`, `cognitive/cognitive_euphoria`, `cognitive/increased_sense_of_humor`, `physical/increased_salivation`, `physical/temporary_erectile_dysfunction`, `cognitive/disinhibition`, `cognitive/increased_libido`, `cognitive/spirituality_enhancement`

**diazepam** (Diazepam)

- visual: `visual/visual_acuity_suppression`
- physical: `physical/sedation`, `physical/motor_control_loss`, `physical/respiratory_depression`, `physical/dizziness`, `physical/physical_euphoria`
- cognitive: `cognitive/delusion`†, `cognitive/thought_deceleration`†, `cognitive/amnesia`†, `cognitive/memory_suppression`, `cognitive/language_suppression`, `cognitive/anxiety`†‡, `cognitive/dream_potentiation`†‡, `cognitive/sleepiness`†‡, `cognitive/thought_disorganization`†‡
- omitted: `physical/muscle_relaxation`, `physical/seizure_suppression`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `cognitive/motivation_suppression`, `cognitive/irritability`‡, `cognitive/disinhibition`, `cognitive/analysis_suppression`, `cognitive/emotion_suppression`, `cognitive/dream_suppression`

**alprazolam** (Alprazolam)

- visual: `visual/visual_acuity_suppression`
- physical: `physical/sedation`, `physical/perception_of_bodily_heaviness`, `physical/appetite_enhancement`, `physical/motor_control_loss`, `physical/respiratory_depression`, `physical/dizziness`
- cognitive: `cognitive/confusion`†, `cognitive/delusion`†, `cognitive/language_suppression`, `cognitive/memory_suppression`, `cognitive/amnesia`†, `cognitive/sleepiness`†, `cognitive/thought_deceleration`†, `cognitive/anxiety`†‡, `cognitive/dream_potentiation`†‡, `cognitive/thought_disorganization`†‡
- omitted: `physical/muscle_relaxation`, `physical/seizure_suppression`, `physical/dry_mouth`, `cognitive/anxiety_suppression`, `cognitive/compulsive_redosing`, `cognitive/cognitive_euphoria`, `cognitive/motivation_suppression`, `cognitive/irritability`‡, `cognitive/analysis_suppression`, `cognitive/disinhibition`, `cognitive/dream_suppression`, `cognitive/emotion_suppression`

**caffeine** (Caffeine)

- physical: `physical/stimulation`, `physical/physical_euphoria`, `physical/appetite_suppression`, `physical/dizziness`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/nausea`, `physical/stamina_enhancement`†
- cognitive: `cognitive/anxiety`†, `cognitive/increased_music_appreciation`, `cognitive/thought_acceleration`†, `cognitive/wakefulness`†, `cognitive/thought_deceleration`†‡
- omitted: `physical/bronchodilation`, `physical/headaches`, `physical/headache_suppression`, `physical/increased_blood_pressure`, `physical/tactile_enhancement`, `physical/teeth_grinding`, `physical/vasoconstriction`, `cognitive/cognitive_euphoria`, `cognitive/cognitive_dysphoria`, `cognitive/compulsive_redosing`, `cognitive/focus_enhancement`, `cognitive/irritability`, `cognitive/motivation_enhancement`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `cognitive/motivation_suppression`‡, `physical/frequent_urination`, `physical/vasodilation`, `cognitive/analysis_enhancement`, `cognitive/ego_inflation`, `cognitive/increased_libido`, `cognitive/memory_enhancement`

**methamphetamine** (Methamphetamine)

- visual: `visual/vibrating_vision`, `visual/double_vision`, `visual/visual_drifting`, `visual/brightness_alteration`, `visual/transformations`
- physical: `physical/stimulation`, `physical/physical_euphoria`, `physical/increased_heart_rate`, `physical/appetite_suppression`, `physical/increased_bodily_temperature`, `physical/increased_perspiration`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/stamina_enhancement`†, `physical/pupil_dilation`, `physical/seizure`
- cognitive: `cognitive/increased_music_appreciation`, `cognitive/thought_acceleration`†, `cognitive/time_distortion`, `cognitive/wakefulness`†, `cognitive/anxiety`†‡, `cognitive/thought_deceleration`†‡, `cognitive/psychosis`†‡
- omitted: `physical/abnormal_heartbeat`, `physical/increased_blood_pressure`, `physical/bronchodilation`, `physical/dehydration`, `physical/neurotoxicity`, `physical/tactile_enhancement`, `physical/tactile_hallucination`, `physical/teeth_grinding`, `physical/vasoconstriction`, `cognitive/compulsive_redosing`, `cognitive/cognitive_euphoria`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/motivation_enhancement`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `cognitive/irritability`‡, `cognitive/motivation_suppression`‡, `physical/sleep_paralysis`‡, `physical/body_odor_alteration`, `physical/frequent_urination`, `physical/temporary_erectile_dysfunction`, `cognitive/analysis_enhancement`, `cognitive/ego_inflation`, `cognitive/increased_libido`, `cognitive/memory_enhancement`, `cognitive/thought_organization`, `cognitive/suicidal_ideation`

**flakka** (α-PVP)

- visual: `visual/vibrating_vision`, `visual/brightness_alteration`, `visual/visual_drifting`, `visual/visual_acuity_suppression`, `visual/peripheral_information_misinterpretation`, `visual/scenarios_and_plots`†
- auditory: `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/appetite_suppression`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/muscle_spasms`†, `physical/seizure`
- cognitive: `cognitive/anxiety`†, `cognitive/paranoia`†, `cognitive/thought_acceleration`†, `cognitive/increased_music_appreciation`, `cognitive/feelings_of_impending_doom`†, `cognitive/time_distortion`, `cognitive/psychosis`†, `cognitive/wakefulness`†, `cognitive/dream_potentiation`†‡, `cognitive/thought_deceleration`†‡
- omitted: `physical/neurotoxicity`, `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/abnormal_heartbeat`, `physical/increased_blood_pressure`, `physical/dehydration`, `physical/dry_mouth`, `physical/mouth_numbing`, `physical/headaches`, `physical/restless_legs`, `physical/vasoconstriction`, `physical/teeth_grinding`, `cognitive/cognitive_euphoria`, `cognitive/immersion_enhancement`, `cognitive/focus_enhancement`, `cognitive/motivation_enhancement`, `cognitive/compulsive_redosing`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `physical/sleep_paralysis`‡, `cognitive/irritability`‡, `cognitive/motivation_suppression`‡, `physical/difficulty_urinating`, `cognitive/disinhibition`, `cognitive/ego_inflation`, `cognitive/increased_libido`, `cognitive/analysis_enhancement`

**bath_salts** (MDPV)

- auditory: `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/stimulation`, `physical/stamina_enhancement`†, `physical/increased_heart_rate`, `physical/muscle_contractions`†, `physical/muscle_spasms`†, `physical/appetite_suppression`, `physical/nausea`
- cognitive: `cognitive/anxiety`†, `cognitive/thought_deceleration`†‡, `cognitive/wakefulness`†, `cognitive/confusion`†, `cognitive/delusion`†, `cognitive/paranoia`†, `cognitive/psychosis`†, `cognitive/time_distortion`, `cognitive/thought_acceleration`†, `cognitive/thought_disorganization`†
- omitted: `physical/neurotoxicity`, `physical/abnormal_heartbeat`, `physical/headaches`, `physical/restless_legs`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `cognitive/irritability`‡, `cognitive/motivation_suppression`‡, `cognitive/cognitive_euphoria`, `cognitive/compulsive_redosing`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_enhancement`, `cognitive/motivation_enhancement`, `physical/gustatory_hallucination`, `physical/diarrhea`, `cognitive/creativity_enhancement`, `cognitive/ego_inflation`, `cognitive/increased_libido`, `cognitive/thought_organization`

**mdma** (MDMA)

- visual: `visual/vibrating_vision`, `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/double_vision`, `visual/tracers`, `visual/symmetrical_texture_repetition`, `visual/geometry`, `visual/external_hallucination`, `visual/internal_hallucination`, `visual/peripheral_information_misinterpretation`, `visual/autonomous_entities`, `visual/colour_shifting`, `visual/perspective_hallucinations`, `visual/scenarios_and_plots`†, `visual/settings_sceneries_and_landscapes`†, `visual/visual_acuity_enhancement`, `visual/visual_drifting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_hallucinations`, `auditory/auditory_distortion`, `auditory/ringing_in_ears`
- physical: `physical/appetite_suppression`, `physical/increased_bodily_temperature`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/muscle_contractions`†, `physical/nausea`, `physical/pain_relief`, `physical/pupil_dilation`, `physical/physical_euphoria`, `physical/stamina_enhancement`†, `physical/stimulation`, `physical/temperature_regulation_suppression`, `physical/seizure`
- cognitive: `cognitive/amnesia`†, `cognitive/delirium`†, `cognitive/confusion`†, `cognitive/increased_music_appreciation`, `cognitive/thought_acceleration`†, `cognitive/time_distortion`, `cognitive/wakefulness`†, `cognitive/anxiety`†‡, `cognitive/dream_potentiation`†‡, `cognitive/thought_deceleration`†‡, `cognitive/thought_disorganization`†‡
- omitted: `physical/abnormal_heartbeat`, `physical/bodily_control_enhancement`, `physical/bronchodilation`, `physical/dehydration`, `physical/dry_mouth`, `physical/excessive_yawning`, `physical/increased_blood_pressure`, `physical/neurotoxicity`, `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/teeth_grinding`, `physical/vasoconstriction`, `physical/brain_zaps`‡, `physical/headaches`‡, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/compulsive_redosing`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/motivation_enhancement`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `cognitive/derealization`‡, `cognitive/irritability`‡, `cognitive/motivation_suppression`‡, `physical/difficulty_urinating`, `physical/temporary_erectile_dysfunction`, `physical/orgasm_suppression`, `cognitive/creativity_enhancement`, `cognitive/decreased_libido`, `cognitive/disinhibition`, `cognitive/ego_inflation`, `cognitive/emotion_enhancement`, `cognitive/mindfulness`, `cognitive/rejuvenation`, `cognitive/existential_self_realization`, `cognitive/unity_and_interconnectedness`, `cognitive/dream_suppression`, `cognitive/suicidal_ideation`, `cognitive/euthymia`

**mda** (MDA)

- visual: `visual/vibrating_vision`, `visual/visual_acuity_enhancement`, `visual/colour_enhancement`, `visual/pattern_recognition_enhancement`†, `visual/tracers`, `visual/after_images`, `visual/symmetrical_texture_repetition`, `visual/geometry`, `visual/peripheral_information_misinterpretation`, `visual/transformations`, `visual/external_hallucination`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/colour_shifting`, `visual/perspective_hallucinations`, `visual/scenarios_and_plots`†, `visual/settings_sceneries_and_landscapes`†, `visual/chromatic_aberration`, `visual/field_of_view_alteration`, `visual/texture_liquidation`, `visual/visual_twisting`
- auditory: `auditory/auditory_enhancement`, `auditory/auditory_hallucinations`, `auditory/auditory_distortion`
- physical: `physical/stimulation`, `physical/sedation`, `physical/perception_of_bodily_heaviness`, `physical/perception_of_bodily_lightness`, `physical/physical_euphoria`, `physical/temperature_regulation_suppression`, `physical/increased_bodily_temperature`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/appetite_suppression`, `physical/pupil_dilation`, `physical/stamina_enhancement`†, `physical/seizure`
- cognitive: `cognitive/time_distortion`, `cognitive/increased_music_appreciation`, `cognitive/thought_acceleration`†, `cognitive/wakefulness`†, `cognitive/anxiety`†‡, `cognitive/dream_potentiation`†‡, `cognitive/thought_deceleration`†‡, `cognitive/thought_disorganization`†‡
- omitted: `physical/neurotoxicity`, `physical/spontaneous_bodily_sensations`, `physical/tactile_enhancement`, `physical/bodily_control_enhancement`, `physical/increased_blood_pressure`, `physical/dehydration`, `physical/excessive_yawning`, `physical/teeth_grinding`, `physical/brain_zaps`‡, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/empathy_affection_and_sociability_enhancement`, `cognitive/increased_sense_of_humor`, `cognitive/laughter_fits`, `cognitive/compulsive_redosing`, `cognitive/focus_enhancement`, `cognitive/immersion_enhancement`, `cognitive/motivation_enhancement`, `cognitive/cognitive_fatigue`‡, `cognitive/depression`‡, `cognitive/derealization`‡, `cognitive/irritability`‡, `cognitive/motivation_suppression`‡, `physical/difficulty_urinating`, `physical/temporary_erectile_dysfunction`, `cognitive/emotion_enhancement`, `cognitive/disinhibition`, `cognitive/novelty_enhancement`, `cognitive/creativity_enhancement`, `cognitive/increased_libido`, `cognitive/mindfulness`, `cognitive/existential_self_realization`, `cognitive/unity_and_interconnectedness`, `cognitive/suicidal_ideation`

**pma** (PMA)

- visual: `visual/vibrating_vision`, `visual/double_vision`, `visual/visual_drifting`, `visual/tracers`
- physical: `physical/stimulation`, `physical/appetite_suppression`, `physical/dizziness`, `physical/increased_bodily_temperature`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/nausea`, `physical/pupil_dilation`, `physical/seizure`
- cognitive: `cognitive/anxiety`†, `cognitive/time_distortion`, `cognitive/wakefulness`†
- omitted: `physical/neurotoxicity`, `physical/abnormal_heartbeat`, `physical/dehydration`, `physical/increased_blood_pressure`, `physical/rapid_breathing`, `physical/teeth_grinding`, `physical/vasoconstriction`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/cognitive_dysphoria`, `physical/temporary_erectile_dysfunction`, `cognitive/dream_suppression`

**ketamine** (Ketamine), `breakthrough: ketamine`

- visual: `visual/double_vision`, `visual/pattern_recognition_suppression`†, `visual/visual_acuity_suppression`, `visual/frame_rate_suppression`, `visual/perspective_distortions`, `visual/environmental_cubism`, `visual/environmental_orbism`, `visual/scenery_slicing`, `visual/machinescapes`, `visual/internal_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/external_hallucination`, `visual/visual_disconnection`, `visual/scenarios_and_plots`†, `visual/geometry`, `visual/visual_twisting`
- auditory: `auditory/auditory_suppression`, `auditory/auditory_distortion`, `auditory/auditory_hallucinations`
- physical: `physical/sedation`, `physical/changes_in_felt_gravity`, `physical/physical_euphoria`, `physical/perception_of_bodily_lightness`, `physical/motor_control_loss`, `physical/pain_relief`, `physical/optical_sliding`†, `physical/dizziness`, `physical/nausea`, `physical/pupil_dilation`, `physical/physical_disconnection`†
- cognitive: `cognitive/synaesthesia`, `cognitive/deja_vu`†, `cognitive/delusion`†, `cognitive/dream_potentiation`†, `cognitive/increased_music_appreciation`, `cognitive/memory_suppression`, `cognitive/amnesia`†, `cognitive/psychosis`†, `cognitive/thought_deceleration`†, `cognitive/time_distortion`, `cognitive/cognitive_disconnection`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/changes_in_felt_bodily_form`, `physical/increased_blood_pressure`, `physical/dehydration`, `physical/tactile_suppression`, `physical/physical_autonomy`, `physical/spatial_disorientation`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/compulsive_redosing`, `cognitive/depersonalization`, `cognitive/derealization`, `cognitive/depression_reduction`, `cognitive/focus_suppression`, `cognitive/immersion_enhancement`, `cognitive/mania`, `cognitive/addiction_suppression`, `cognitive/near_death_experience`, `physical/increased_salivation`, `physical/gustatory_hallucination`, `physical/difficulty_urinating`, `cognitive/decreased_libido`, `physical/orgasm_suppression`, `cognitive/analysis_suppression`, `cognitive/conceptual_thinking`, `cognitive/disinhibition`, `cognitive/ego_inflation`, `cognitive/introspection`, `cognitive/personal_bias_suppression`, `cognitive/suggestibility_enhancement`, `cognitive/existential_self_realization`, `cognitive/identity_alteration`, `cognitive/spirituality_enhancement`

**pcp** (PCP), `breakthrough: pcp`

- visual: `visual/double_vision`, `visual/frame_rate_suppression`, `visual/pattern_recognition_suppression`†, `visual/visual_acuity_suppression`, `visual/environmental_orbism`, `visual/perspective_distortions`, `visual/geometry`, `visual/internal_hallucination`, `visual/external_hallucination`, `visual/environmental_cubism`, `visual/object_activation`, `visual/scenery_slicing`, `visual/unspeakable_horrors`†, `visual/visual_disconnection`, `visual/visual_twisting`
- auditory: `auditory/auditory_distortion`, `auditory/auditory_hallucinations`, `auditory/auditory_suppression`
- physical: `physical/stimulation`, `physical/pain_relief`, `physical/dizziness`, `physical/motor_control_loss`, `physical/nausea`, `physical/optical_sliding`†, `physical/perception_of_bodily_lightness`, `physical/physical_euphoria`, `physical/appetite_enhancement`, `physical/physical_disconnection`†
- cognitive: `cognitive/cognitive_disconnection`†, `cognitive/amnesia`†, `cognitive/delusion`†, `cognitive/deja_vu`†, `cognitive/ego_death`†, `cognitive/feelings_of_impending_doom`†, `cognitive/memory_suppression`, `cognitive/psychosis`†, `cognitive/thought_acceleration`†, `cognitive/thought_deceleration`†, `cognitive/thought_disorganization`†, `cognitive/time_distortion`
- omitted: `physical/neurotoxicity`, `physical/physical_autonomy`, `physical/spontaneous_bodily_sensations`, `physical/tactile_suppression`, `cognitive/visual_temporal_spatial_cognitive_distortion`, `cognitive/anxiety_suppression`, `cognitive/cognitive_euphoria`, `cognitive/compulsive_redosing`, `cognitive/depersonalization`, `cognitive/derealization`, `cognitive/immersion_enhancement`, `cognitive/mania`, `cognitive/increased_libido`, `physical/bowel_movements`, `cognitive/analysis_suppression`, `cognitive/conceptual_thinking`, `cognitive/creativity_enhancement`, `cognitive/disinhibition`, `cognitive/ego_inflation`, `cognitive/introspection`, `cognitive/suicidal_ideation`, `cognitive/thought_connectivity`

**atropine** (Datura)

- visual: `visual/visual_acuity_suppression`, `visual/double_vision`, `visual/pattern_recognition_suppression`†, `visual/vibrating_vision`, `visual/visual_drifting`, `visual/after_images`, `visual/visual_haze`, `visual/object_alteration`, `visual/external_hallucination`, `visual/autonomous_entities`, `visual/settings_sceneries_and_landscapes`†, `visual/perspective_hallucinations`, `visual/internal_hallucination`, `visual/peripheral_information_misinterpretation`, `visual/shadow_people`, `visual/unspeakable_horrors`†, `visual/object_activation`, `visual/brightness_alteration`, `visual/scenarios_and_plots`†, `visual/transformations`, `visual/visual_twisting`
- auditory: `auditory/auditory_suppression`, `auditory/auditory_hallucinations`
- physical: `physical/sedation`, `physical/stimulation`, `physical/perception_of_bodily_heaviness`, `physical/respiratory_depression`, `physical/dizziness`, `physical/increased_bodily_temperature`, `physical/increased_heart_rate`, `physical/increased_perspiration`, `physical/motor_control_loss`, `physical/muscle_spasms`†, `physical/nausea`, `physical/physical_fatigue`†, `physical/pupil_dilation`, `physical/seizure`
- cognitive: `cognitive/sleepiness`†, `cognitive/wakefulness`†, `cognitive/amnesia`†, `cognitive/anxiety`†, `cognitive/confusion`†, `cognitive/delirium`†, `cognitive/delusion`†, `cognitive/dream_potentiation`†, `cognitive/feelings_of_impending_doom`†, `cognitive/language_suppression`, `cognitive/memory_suppression`, `cognitive/paranoia`†, `cognitive/psychosis`†, `cognitive/time_distortion`, `cognitive/thought_deceleration`†, `cognitive/thought_disorganization`†
- omitted: `physical/spontaneous_bodily_sensations`, `physical/abnormal_heartbeat`, `physical/bronchodilation`, `physical/dehydration`, `physical/increased_blood_pressure`, `physical/muscle_cramps`, `physical/nausea_suppression`, `physical/restless_legs`, `physical/tactile_enhancement`, `physical/tactile_hallucination`, `physical/tactile_suppression`, `physical/photosensitivity`, `cognitive/motivation_suppression`, `cognitive/cognitive_dysphoria`, `cognitive/cognitive_fatigue`, `cognitive/depersonalization`, `cognitive/depression`, `cognitive/derealization`, `cognitive/focus_suppression`, `cognitive/information_processing_suppression`, `physical/constipation`, `physical/gustatory_hallucination`, `physical/olfactory_hallucination`, `physical/temporary_erectile_dysfunction`, `physical/difficulty_urinating`, `physical/frequent_urination`, `cognitive/increased_libido`, `cognitive/emotion_suppression`, `cognitive/suggestibility_enhancement`

**steroids** (none (game-defined))

- physical: `physical/strength_enhancement`, `physical/appetite_enhancement`

Overrides to the global start tier: cannabis and salvia `visual/geometry`, cannabis `cognitive/psychosis`† and `visual/visual_disconnection` start at heavy. Cannabis `visual/internal_hallucination` starts at strong. Nicotine `physical/stimulation` starts at threshold. Alcohol `physical/delirium_tremens` is after-effect only and needs 3 heavy days in a row. Psilocybin, LSD and ALD-52 `visual/geometry` starts at threshold.

Weights of `visual/geometry` that hold a substance at its documented level (rulings P4-R19 and P4-R20): cannabis, ketamine, PCP and salvia 0.5 (level 4 of 8), 5-MeO-DMT 0.875 (level 7).

Geometry styles (`geometry_style`): fractal for LSD, ALD-52, 2C-B, 25B-NBOMe and salvia. Organic for psilocybin, mescaline, ayahuasca, LSA and 5-MeO-DMT. Mechanical for DMT. Lattice for MDMA, MDA, ketamine, cannabis and PCP.


#### A1 modules (checked 2026-12-07)

The four amendment A1 modules of `docs/effect-library.md` have an Effect Index page. Only `texture_liquidation` also has a PsychonautWiki page. No substance page lists any of them, and the Effect Index substance pages list none either.

Owner rule P4-R10 (2026-12-07), quoted: "the visuals should be what is documented like realife so if its possible to see that at a certain dosage yes add it". For these four modules the Effect Index class statements count, because no substance page lists these newer effect names (ruling P4-R11 (d)).

Class assignments, as applied to the substance files:

| Module | Start tier | Substances | Effect Index source |
|---|---|---|---|
| `visual/chromatic_aberration` | common | the psychedelic class: `25b_nbome`, `5_meo_dmt`, `ald52`, `ayahuasca`, `dmt`, `lsa`, `lsd`, `mescaline`, `psilocybin`, `two_cb`, `salvia`, `mda` | https://www.effectindex.com/effects/chromatic-aberration ("moderate dosages of psychedelic compounds") |
| `visual/field_of_view_alteration` | common | the psychedelic class | https://www.effectindex.com/effects/field-of-view-alteration ("moderate dosages of psychedelic compounds") |
| `visual/texture_liquidation` | common | the psychedelic class | https://www.effectindex.com/effects/texture-liquidation and https://psychonautwiki.org/wiki/Texture_liquidation ("moderate dosages of psychedelic compounds") |
| `visual/visual_twisting` | heavy | the psychedelic class, `ketamine`, `pcp`, `atropine` | https://www.effectindex.com/effects/visual-twisting ("heavy dosages of hallucinogenic compounds, such as psychedelics, dissociatives, and deliriants") |

- Effect Index names LSD, psilocybin and mescaline in the summary sentence of the first three pages. The class statement extends them to the other psychedelics.
- `visual/colour_suppression` stays unassigned. Its page names only antipsychotics.
- `visual/entity_contact` stays the alias of `visual/autonomous_entities`. It has no PsychonautWiki page.
- The ketamine and PCP breakthroughs still drive the twist warp through `visual/breakthrough` (library section 4.3).

### 4.10 Effect catalog

224 effects. Kind comes from `docs/effect-library.md`, which is the authority. module = the library has a module for it. closest = the library maps it to another effect (alias), and its intensity is added to that effect. omitted = no module (reason in the last column).

| Effect id | Wiki effect | Start tier | Kind | Game form or reason | Used by |
|---|---|---|---|---|---|
| `auditory/auditory_distortion` | Auditory distortion | light | module | Sound engine: pitch wobble and filtering. | 19 |
| `auditory/auditory_enhancement` | Auditory enhancement | light | module | Sound engine: louder, clearer sounds (volume up, no muffling). | 14 |
| `auditory/auditory_hallucinations` | Auditory hallucinations | common | module | Sound engine: phantom sounds (footsteps, voices, mob noises). | 18 |
| `auditory/auditory_suppression` | Auditory suppression | light | module | Sound engine: muffled, quieter sounds. | 5 |
| `auditory/ringing_in_ears` | Tinnitus | light | module | Sound engine: a soft high tone that fades in and out. | 2 |
| `cognitive/addiction_suppression` | Addiction suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 6 |
| `cognitive/amnesia` | Amnesia | strong | closest | Closest: intensity is added to `cognitive/memory_suppression` (library alias). | 9 |
| `cognitive/analysis_enhancement` | Analysis enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 15 |
| `cognitive/analysis_suppression` | Analysis suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 7 |
| `cognitive/anxiety` | Anxiety | light | closest | Closest: intensity is added to `physical/increased_heart_rate` (library alias). | 21 |
| `cognitive/anxiety_suppression` | Anxiety suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 19 |
| `cognitive/autonomous_voice_communication` | Autonomous voice communication | light | closest | Closest: intensity is added to `visual/autonomous_entities` (library alias). | 6 |
| `cognitive/catharsis` | Catharsis | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 4 |
| `cognitive/cognitive_disconnection` | Cognitive disconnection | strong | closest | Closest: intensity is added to `cognitive/memory_suppression` (library alias). | 2 |
| `cognitive/cognitive_dysphoria` | Cognitive dysphoria | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `cognitive/cognitive_euphoria` | Cognitive euphoria | threshold | omitted | Omitted: an inner feeling with no honest game channel (section 12 class A). | 28 |
| `cognitive/cognitive_fatigue` | Cognitive fatigue | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 9 |
| `cognitive/compulsive_redosing` | Compulsive redosing | light | omitted | Omitted as a module: the craving and redosing mechanic belongs to the Plan 3 substance engine. | 19 |
| `cognitive/conceptual_thinking` | Conceptual thinking | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 13 |
| `cognitive/confusion` | Confusion | light | closest | Closest: intensity is added to `cognitive/language_suppression` (library alias). | 7 |
| `cognitive/creativity_enhancement` | Creativity enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 12 |
| `cognitive/creativity_suppression` | Creativity suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/decreased_libido` | Decreased libido | light | omitted | Omitted: out of scope for the game. | 12 |
| `cognitive/deja_vu` | Déjà vu | light | closest | Closest: intensity is added to `cognitive/thought_loops` (library alias). | 8 |
| `cognitive/delirium` | Delirium | common | closest | Closest: intensity is added to `visual/external_hallucination` (library alias). | 2 |
| `cognitive/delusion` | Delusion | light | closest | Closest: intensity is added to `visual/external_hallucination` (library alias). | 18 |
| `cognitive/depersonalization` | Depersonalization | common | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `cognitive/depression` | Depression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 9 |
| `cognitive/depression_reduction` | Depression reduction | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/derealization` | Derealization | common | omitted | Omitted: inner feeling or thought with no honest game channel. | 6 |
| `cognitive/disinhibition` | Disinhibition | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 10 |
| `cognitive/dream_potentiation` | Dream potentiation | light | closest | Closest: intensity is added to `visual/internal_hallucination` (library alias). | 16 |
| `cognitive/dream_suppression` | Dream suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `cognitive/ego_death` | Ego death | heavy | closest | Closest: intensity is added to `cognitive/memory_suppression` (library alias). | 11 |
| `cognitive/ego_inflation` | Ego inflation | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/ego_replacement` | Ego replacement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 6 |
| `cognitive/emotion_enhancement` | Emotion enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 14 |
| `cognitive/emotion_suppression` | Emotion suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/empathy_affection_and_sociability_enhancement` | Empathy, affection, and sociability enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 16 |
| `cognitive/enhancement_and_suppression_cycles` | Enhancement and suppression cycles | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 2 |
| `cognitive/euthymia` | Euthymia | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 6 |
| `cognitive/existential_self_realization` | Existential self-realization | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/feelings_of_eternalism` | Perception of eternalism | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/feelings_of_impending_doom` | Feelings of impending doom | light | closest | Closest: intensity is added to `visual/shadow_people` (library alias). | 7 |
| `cognitive/feelings_of_interdependent_opposites` | Perception of interdependent opposites | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/feelings_of_predeterminism` | Perception of predeterminism | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/feelings_of_self_design` | Perception of self-design | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/focus_enhancement` | Focus enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 13 |
| `cognitive/focus_suppression` | Focus suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 4 |
| `cognitive/identity_alteration` | Identity alteration | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/immersion_enhancement` | Immersion enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 16 |
| `cognitive/increased_libido` | Increased libido | light | omitted | Omitted: out of scope for the game. | 19 |
| `cognitive/increased_music_appreciation` | Increased music appreciation | light | module | Music volume up; drug music (DrugMusicManager) plays. | 25 |
| `cognitive/increased_sense_of_humor` | Increased sense of humor | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 7 |
| `cognitive/information_processing_suppression` | Information processing suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 2 |
| `cognitive/introspection` | Introspection | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/irritability` | Irritability | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 14 |
| `cognitive/language_suppression` | Language suppression | light | module | Chat distortion in and out (MessageDistorter). | 8 |
| `cognitive/laughter_fits` | Laughter fits | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 8 |
| `cognitive/mania` | Mania | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/memory_enhancement` | Memory enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `cognitive/memory_formation_enhancement` | Memory formation enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/memory_suppression` | Memory suppression | common | module | HUD and inventory obscuring: item names, then coordinates, then hotbar. | 19 |
| `cognitive/mindfulness` | Mindfulness | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 8 |
| `cognitive/motivation_enhancement` | Motivation enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/motivation_suppression` | Motivation suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/multiple_thought_streams` | Multiple thought streams | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 4 |
| `cognitive/near_death_experience` | Near-death experience | heavy | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/novelty_enhancement` | Novelty enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/paranoia` | Paranoia | light | closest | Closest: intensity is added to `visual/shadow_people` (library alias). | 7 |
| `cognitive/perceived_exposure_to_inner_mechanics_of_consciousness` | Perceived exposure to inner mechanics of consciousness | heavy | omitted | Omitted: the geometry entry of each substance already shows it, a second entry would lift it past its documented level. | 3 |
| `cognitive/personal_bias_suppression` | Personal bias suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 9 |
| `cognitive/personal_meaning_enhancement` | Personal meaning enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `cognitive/personality_regression` | Personality regression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 4 |
| `cognitive/psychosis` | Psychosis | strong | closest | Closest: intensity is added to `visual/external_hallucination` (library alias). | 7 |
| `cognitive/rejuvenation` | Rejuvenation | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 7 |
| `cognitive/simultaneous_emotions` | Simultaneous emotions | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 3 |
| `cognitive/sleepiness` | Sleepiness | light | closest | Closest: intensity is added to `physical/sedation` (library alias). | 7 |
| `cognitive/spirituality_enhancement` | Spirituality enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/suggestibility_enhancement` | Suggestibility enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 9 |
| `cognitive/suggestibility_suppression` | Suggestibility suppression | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 2 |
| `cognitive/suicidal_ideation` | Suicidal ideation | light | omitted | Omitted: out of scope for the game. | 4 |
| `cognitive/synaesthesia` | Synaesthesia | light | module | Sounds spawn colour flashes at their source (client particles). | 10 |
| `cognitive/thought_acceleration` | Thought acceleration | light | closest | Closest: intensity is added to `physical/stimulation` (library alias). | 18 |
| `cognitive/thought_connectivity` | Thought connectivity | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 11 |
| `cognitive/thought_deceleration` | Thought deceleration | light | closest | Closest: intensity is added to `physical/sedation` (library alias). | 19 |
| `cognitive/thought_disorganization` | Thought disorganization | light | closest | Closest: intensity is added to `cognitive/language_suppression` (library alias). | 9 |
| `cognitive/thought_loops` | Thought loops | light | module | Recent chat line or sound repeats. | 5 |
| `cognitive/thought_organization` | Thought organization | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 6 |
| `cognitive/time_distortion` | Time distortion | light | module | HUD clock drift; day-time display runs fast or slow. | 23 |
| `cognitive/unity_and_interconnectedness` | Unity and interconnectedness | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 12 |
| `cognitive/visual_temporal_spatial_cognitive_distortion` | Temporal-spatial-cognitive distortion | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 1 |
| `cognitive/wakefulness` | Wakefulness | threshold | closest | Closest: intensity is added to `physical/stimulation` (library alias). | 19 |
| `physical/abnormal_heartbeat` | Abnormal heartbeat | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 8 |
| `physical/appetite_enhancement` | Appetite enhancement | threshold | module | Hunger drains faster. | 5 |
| `physical/appetite_suppression` | Appetite suppression | threshold | module | Hunger drains slower (hungerSuppression). | 24 |
| `physical/bodily_control_enhancement` | Bodily control enhancement | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 8 |
| `physical/bodily_pressures` | Bodily pressures | light | omitted | Omitted: sensory channel the game does not have. | 2 |
| `physical/body_odor_alteration` | Body odor alteration | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/bowel_movements` | Bowel movements | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 2 |
| `physical/brain_zaps` | Brain zaps | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/bronchodilation` | Bronchodilation | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 6 |
| `physical/changes_in_felt_bodily_form` | Changes in felt bodily form | light | omitted | Omitted: sensory channel the game does not have. | 8 |
| `physical/changes_in_felt_gravity` | Changes in felt gravity | light | module | Camera leans to one side, and walking drifts toward it. | 6 |
| `physical/constipation` | Constipation | light | omitted | Omitted: bodily function with no game analogue. | 8 |
| `physical/cough_suppression` | Cough suppression | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 7 |
| `physical/decreased_blood_pressure` | Decreased blood pressure | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/decreased_bodily_temperature` | Decreased bodily temperature | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/decreased_heart_rate` | Decreased heart rate | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/dehydration` | Dehydration | light | omitted | Omitted: the game has no thirst need, and food already maps to appetite. | 15 |
| `physical/delirium_tremens` | Delirium tremens | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/diarrhea` | Diarrhea | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 2 |
| `physical/difficulty_urinating` | Difficulty urinating | light | omitted | Omitted: bodily function with no game analogue. | 16 |
| `physical/dizziness` | Dizziness | light | module | Camera sway (viewWobblyness). | 13 |
| `physical/dry_mouth` | Dry mouth | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 5 |
| `physical/excessive_yawning` | Excessive yawning | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 6 |
| `physical/frequent_urination` | Frequent urination | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 7 |
| `physical/gustatory_enhancement` | Gustatory enhancement | light | omitted | Omitted: sensory channel the game does not have. | 2 |
| `physical/gustatory_hallucination` | Gustatory hallucination | light | omitted | Omitted: sensory channel the game does not have. | 3 |
| `physical/headache_suppression` | Headache suppression | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/headaches` | Headaches | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 8 |
| `physical/increased_blood_pressure` | Increased blood pressure | light | omitted | Omitted: no perceivable game channel. | 16 |
| `physical/increased_bodily_temperature` | Increased bodily temperature | light | module | Heat haze overlay; exhaustion rises in hot biomes; hyperthermia risk in interactions. | 9 |
| `physical/increased_heart_rate` | Increased heart rate | threshold | module | Heartbeat sound speeds up (heartbeat channel). | 18 |
| `physical/increased_perspiration` | Increased perspiration | light | module | Module: see `docs/effect-library.md`. | 20 |
| `physical/increased_salivation` | Increased salivation | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 7 |
| `physical/insomnia` | Insomnia | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/itchiness` | Itchiness | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 7 |
| `physical/motor_control_loss` | Motor control loss | common | module | Slower turning, input jitter and stumbles (handTremble, movement modifier). | 12 |
| `physical/mouth_numbing` | Mouth numbing | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 4 |
| `physical/muscle_contractions` | Muscle contractions | light | closest | Closest: intensity is added to `physical/motor_control_loss` (library alias). | 10 |
| `physical/muscle_cramps` | Muscle cramps | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/muscle_relaxation` | Muscle relaxation | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 8 |
| `physical/muscle_spasms` | Muscle spasms | light | closest | Closest: intensity is added to `physical/motor_control_loss` (library alias). | 10 |
| `physical/muscle_tension` | Muscle tension | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/muscle_tremors` | Muscle tremors | light | closest | Closest: intensity is added to `physical/motor_control_loss` (library alias). | 1 |
| `physical/nausea` | Nausea | common | module | Vanilla nausea wobble; vomiting (existing vomit system) from intensity 0.5 in the come-up, with half the chance at the peak. | 26 |
| `physical/nausea_suppression` | Nausea suppression | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 2 |
| `physical/neurogenesis` | Neurogenesis | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/neuroplasticity` | Neuroplasticity | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/neurotoxicity` | Neurotoxicity | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 9 |
| `physical/olfactory_enhancement` | Olfactory enhancement | light | omitted | Omitted: sensory channel the game does not have. | 1 |
| `physical/olfactory_hallucination` | Olfactory hallucination | light | omitted | Omitted: sensory channel the game does not have. | 2 |
| `physical/optical_sliding` | Optical sliding | light | closest | Closest: intensity is added to `visual/visual_drifting` (library alias). | 2 |
| `physical/orgasm_suppression` | Orgasm suppression | light | omitted | Omitted: out of scope for the game. | 10 |
| `physical/pain_relief` | Pain relief | threshold | module | Damage taken reduced; hurt camera shake reduced. | 17 |
| `physical/perception_of_bodily_heaviness` | Perception of bodily heaviness | light | module | Movement speed and jump height down. | 9 |
| `physical/perception_of_bodily_lightness` | Perception of bodily lightness | light | module | Jump height up, slower falling (weightlessness). | 8 |
| `physical/photophobia` | Photophobia | light | closest | Closest: intensity is added to `physical/pupil_dilation` (library alias). | 1 |
| `physical/photosensitivity` | Photosensitivity | light | omitted | Omitted: sensory channel the game does not have. | 1 |
| `physical/physical_autonomy` | Physical autonomy | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `physical/physical_disconnection` | Physical disconnection | strong | closest | Closest: intensity is added to `physical/motor_control_loss` (library alias). | 2 |
| `physical/physical_euphoria` | Physical euphoria | threshold | module | Slow regeneration. | 26 |
| `physical/physical_fatigue` | Physical fatigue | light | closest | Closest: intensity is added to `physical/sedation` (library alias). | 2 |
| `physical/pupil_constriction` | Pupil constriction | light | closest | Closest: intensity is added to `visual/brightness_alteration` (library alias). | 8 |
| `physical/pupil_dilation` | Pupil dilation | light | module | Module: see `docs/effect-library.md`. | 17 |
| `physical/rapid_breathing` | Rapid breathing | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/red_eye` | Red eye | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/respiratory_depression` | Respiratory depression | strong | module | Air drains on land at strong tier; respiratory_failure damage when it runs out (overdose path). | 12 |
| `physical/restless_legs` | Restless leg syndrome | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/runny_nose` | Runny nose | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/sedation` | Sedation | threshold | module | Movement, attack and dig speed down; drowsiness channel. | 20 |
| `physical/seizure` | Seizure | heavy | module | No-flash collapse event (decided, judgment call 25): camera shake, dim vignette, muffled sound, input lock with forced crouch or prone pose, then a dazed after-effect. Trigger owned by Plan 3, presentation by Plan 4. | 11 |
| `physical/seizure_suppression` | Seizure suppression | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/skin_flushing` | Skin flushing | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 5 |
| `physical/sleep_paralysis` | Sleep paralysis | strong | omitted | Omitted: bodily function or vital sign with no game analogue. | 3 |
| `physical/spatial_disorientation` | Spatial disorientation | light | omitted | Omitted: inner feeling or thought with no honest game channel. | 5 |
| `physical/spontaneous_bodily_sensations` | Spontaneous bodily sensations | light | omitted | Omitted: no tactile channel. | 19 |
| `physical/stamina_enhancement` | Stamina enhancement | light | closest | Closest: intensity is added to `physical/stimulation` (library alias). | 8 |
| `physical/stimulation` | Stimulation | threshold | module | Movement, attack and dig speed up; randomJump at strong tier. | 20 |
| `physical/stomach_cramps` | Stomach cramps | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 4 |
| `physical/strength_enhancement` | Strength enhancement | light | module | Game-only (steroids): attack damage up. | 1 |
| `physical/sudden_loss_of_consciousness_when_walking` | Sudden loss of consciousness when walking | heavy | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `physical/tactile_enhancement` | Tactile enhancement | light | omitted | Omitted: no tactile channel. | 13 |
| `physical/tactile_hallucination` | Tactile hallucination | light | omitted | Omitted: sensory channel the game does not have. | 3 |
| `physical/tactile_suppression` | Tactile suppression | light | omitted | Omitted: sensory channel the game does not have. | 4 |
| `physical/teeth_grinding` | Teeth grinding | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 9 |
| `physical/temperature_regulation_suppression` | Temperature regulation suppression | light | module | Biome cold and heat effects build faster. | 7 |
| `physical/temporary_erectile_dysfunction` | Temporary erectile dysfunction | light | omitted | Omitted: out of scope for the game. | 8 |
| `physical/vasoconstriction` | Vasoconstriction | light | omitted | Omitted: no perceivable game channel. | 10 |
| `physical/vasodilation` | Vasodilation | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 2 |
| `physical/watery_eyes` | Watery eyes | light | omitted | Omitted: bodily function or vital sign with no game analogue. | 1 |
| `visual/after_images` | After images | common | module | Plan 4 module: persistent-target afterglow of bright areas. | 11 |
| `visual/autonomous_entities` | Autonomous entities | strong | module | Hallucination entities with ChatBot lines; speech level follows intensity. | 10 |
| `visual/brightness_alteration` | Brightness alteration | light | module | Plan 4 colour pass: brightness up or down. | 4 |
| `visual/colour_enhancement` | Colour enhancement | threshold | module | Plan 4 colour pass: saturation and vibrance. | 13 |
| `visual/colour_replacement` | Colour replacement | light | module | Plan 4 colour pass: static hue remap. | 1 |
| `visual/colour_shifting` | Colour shifting | light | module | Plan 4 colour pass: cycling hue (old HUE_AMPLITUDE). | 10 |
| `visual/colour_tinting` | Colour tinting | light | module | Plan 4 colour pass: full-screen tint. | 3 |
| `visual/depth_perception_distortions` | Depth perception distortions | light | module | Plan 4 distortion pass: depth-weighted displacement. | 6 |
| `visual/diffraction` | Diffraction | light | module | Plan 4 bloom: rainbow fringes on bright areas. | 1 |
| `visual/double_vision` | Double vision | common | module | Plan 4 distortion pass: double vision. | 12 |
| `visual/environmental_cubism` | Environmental cubism | common | module | Plan 4 module: square segmentation that drifts. | 2 |
| `visual/environmental_orbism` | Environmental orbism | common | module | Plan 4 module: round segmentation that drifts. | 4 |
| `visual/environmental_patterning` | Environmental patterning | light | module | Plan 4 module: texture-locked patterns. | 2 |
| `visual/external_hallucination` | External hallucination | common | module | Hallucination entities (HallucinationManager), drawn through entity render state. | 12 |
| `visual/frame_rate_enhancement` | Frame rate enhancement | light | omitted | Omitted: the game cannot show more frames than it renders, and no gameplay equivalent exists. | 2 |
| `visual/frame_rate_suppression` | Frame rate suppression | light | module | Plan 4 module: held frames (stutter). | 2 |
| `visual/geometry` | Geometry | light | module | Plan 4 module: geometry overlay, wiki levels 1 to 8 map to intensity bands. | 16 |
| `visual/internal_hallucination` | Internal hallucination | light | module | Module: see `docs/effect-library.md`. | 22 |
| `visual/machinescapes` | Machinescapes | heavy | module | Plan 4 module: share of geometry cells drawn in the mechanical style. | 7 |
| `visual/magnification` | Magnification | light | module | FOV narrowing (zoom) through the FOV hook. | 4 |
| `visual/object_activation` | Object activation | common | module | Blocks breathe under the crosshair. After a long stare an idle entity turns or slides (render only). | 1 |
| `visual/object_alteration` | Object alteration | light | module | Module: see `docs/effect-library.md`. | 1 |
| `visual/pattern_recognition_enhancement` | Pattern recognition enhancement | light | closest | Closest: intensity is added to `visual/environmental_patterning` (library alias). | 12 |
| `visual/pattern_recognition_suppression` | Pattern recognition suppression | light | closest | Closest: intensity is added to `cognitive/memory_suppression` (library alias). | 4 |
| `visual/peripheral_information_misinterpretation` | Peripheral information misinterpretation | common | module | Hallucination entity at the screen edge that vanishes when looked at. | 7 |
| `visual/perspective_distortions` | Perspective distortions | light | module | FOV oscillation through the FOV hook. | 6 |
| `visual/perspective_hallucinations` | Perspective hallucinations | strong | module | Module: see `docs/effect-library.md`. | 10 |
| `visual/recursion` | Recursion | strong | module | Plan 4 module: recursion (kaleidoscope_recursion). | 6 |
| `visual/scenarios_and_plots` | Scenarios and plots | light | closest | Closest: intensity is added to `visual/internal_hallucination` (library alias). | 11 |
| `visual/scenery_slicing` | Scenery slicing | common | module | Plan 4 module: sliced screen sections that drift and reset. | 10 |
| `visual/settings_sceneries_and_landscapes` | Settings, sceneries, and landscapes | strong | closest | Closest: intensity is added to `visual/internal_hallucination` (library alias). | 10 |
| `visual/shadow_people` | Shadow people | common | module | Dark humanoid hallucination entity in the periphery. | 1 |
| `visual/symmetrical_texture_repetition` | Symmetrical texture repetition | light | module | Plan 4 module: mirrored texture repetition. | 11 |
| `visual/tracers` | Tracers | common | module | Plan 4 module: real motion trails on a persistent target. | 12 |
| `visual/transformations` | Transformations | common | module | EntityIdentitySwapHallucination: mobs look like other mobs. | 12 |
| `visual/unspeakable_horrors` | Unspeakable horrors | heavy | closest | Closest: intensity is added to `visual/shadow_people` (library alias). | 1 |
| `visual/vibrating_vision` | Vibrating vision | light | module | Camera micro-shake (viewTremble). | 7 |
| `visual/visual_acuity_enhancement` | Visual acuity enhancement | light | module | Plan 4 colour pass: sharpen. | 11 |
| `visual/visual_acuity_suppression` | Visual acuity suppression | light | module | Plan 4 module: blur. | 10 |
| `visual/visual_disconnection` | Visual disconnection | strong | module | Module: see `docs/effect-library.md`. | 4 |
| `visual/visual_drifting` | Visual drifting | light | module | Plan 4 distortion pass: drifting (breathing, flowing, melting, morphing); old waves effects. | 15 |
| `visual/visual_haze` | Visual haze | light | module | Plan 4 module: haze or fog. | 3 |

## 5. Production chains (item and machine names only)

Arrows mean "becomes". Brackets name the machine. "crafting" is the crafting table.

### 5.1 Original and retained chains

| Substance | Chain |
|---|---|
| cannabis | weed crop: weed_bud, weed_leaf, weed_seeds. weed_bud [drying table] dried_weed_bud. dried_weed_bud + rolling_paper [crafting] weed_joint. dried_weed_bud [compound extractor] weed_extract. weed_extract [crafting] cake_bar. dried_weed_bud + cocoa beans + wheat [crafting] hash_muffin. weed_leaf + water [flask] cannabis tea. |
| nicotine | tobacco_plant crop: tobacco. tobacco [drying table] dried_tobacco [crafting] cigarette, cigar. tobacco [compound extractor] nic [crafting] sourin_air. |
| cocaine | coca crop: coca_leaf. coca_leaf + water [crafting] coca_mulch [furnace] cocaine_dust [crafting] cocaine_powder [furnace] cocaine_rock. cocaine_powder + syringe + water [crafting] cocaine_syringe. cocaine_powder + milk + egg + wheat [crafting] coke_cake. coca_leaf [drying table] dried_coca_leaves. |
| lsd | wheat or rye: ergorot_infected_wheat (drop or crafting). ergorot_infected_wheat [compound extractor] ergotamine. ergotamine + de_ionized_water + strainer [crafting] lysergic_acid. vinegar + de_ionized_water [compound compressor] ammonia. ammonia + iron ingot [compound compressor] diethylamine. diethylamine + lysergic_acid [compound compressor] lsd_bottle. lsd_bottle + blotter [crafting] lsd_blotter, or lsd_bottle + blotter_sheet [crafting] lsd_blotter_sheet, torn into lsd_blotter tabs (6.1). Long Psychedelicraft branch: ergorot_infected_wheat [mortar and pestle] ergot_powder, + eth_hcl [mixing table] defat_ergot [compound extractor] ergot_alkaloids, + sodium_hydroxide [mixing table] neutral_ergot_alkaloids [compound extractor] ergopeptines, + de_ionized_water [mixing table] dissolved_ergopeptines [furnace] dissolved_ergopeptines_acid, + strainer [crafting] lysergic_acid. |
| ald52 | lsd_bottle [furnace] orangesunshine_bottle, or lsd_bottle + diethylamine [compound compressor] orangesunshine_bottle. orangesunshine_bottle + blotter [crafting] orangesunshine_blotter, or orangesunshine_bottle + blotter_sheet [crafting] orangesunshine_blotter_sheet, torn into orangesunshine_blotter tabs (6.1). |
| psilocybin | red_shrooms and brown_shrooms (worldgen, crops, or vanilla mushroom [drying table]). red_shrooms [drying table] dried_red_shrooms. brown_shrooms [drying table] dried_brown_shrooms. mushroom_cubensis [compound extractor] psilocybin. |
| mescaline | peyote_plant: peyote. peyote [drying table] dried_peyote. peyote or san_pedro [compound extractor] mescaline. mescaline + water bottle [crafting] mescaline_tea. dried_peyote + rolling_paper [crafting] peyote_joint. |
| lsa | morning_glory on lattice: morning_glory, morning_glory_seeds. morning_glory_seeds + water [flask] morning glory extract. paper + morning glory extract [crafting] lsa_blotter. |
| dmt | log + strainer [crafting] root_bark. root_bark + de_ionized_water + vinegar [crafting] bark_solution_1 [furnace] bark_solution_2, + strainer + glass bottle [crafting] bark_solution_3 [fridge] bark_solution_4, + sodium_hydroxide [crafting] bark_solution_5 [fridge] dmt. dmt [furnace] dmt_5_meo. |
| ayahuasca | ayahuasca vine (jungle): ayahuasca_block. ayahuasca_block + root_bark + water bucket + bowl [crafting] ayahuasca. |
| opium, morphine, codeine | vanilla poppy + shears: cut_poppy. glass bottle on mature cut_poppy: opium_bottle_0 [fridge] opium_bottle_1 [fridge] opium_bottle_2 [fridge] opium_bottle_3. opium_bottle_3 [furnace] morphine_bottle. morphine_bottle + syringe [crafting] morphine_syringe. opium_bottle_3 + smoking_pipe [crafting] opium_pipe. mdma [compound compressor] codeine. opium_bottle_3 + syringe [compound extractor] naloxone. |
| kratom | kratom crop: kratom_leaves [drying table] dried_kratom [mortar and pestle] kratom_powder. |
| salvia | salvia crop: salvia_leaves [drying table] dried_salvia [compound extractor] salvia_extract. |
| atropine | belladonna (dark forest): belladonna_berries, belladonna_leaf [drying table] dried_belladonna_leaf. jimsonweed (jungle): jimsonweed_leaf [drying table] dried_jimsonweed_leaf. seeds + water [flask] belladonna or jimsonweed extract. |
| caffeine | coffea crop: coffea_cherries [furnace] coffee_beans. coffee_beans + water [flask] coffee. coffee [furnace, in a container] hot coffee. |
| alcohol | crops and fruit + water [mash tub] mash fluid, then fermentation, distillation [distillery] and maturation [barrel] as on R. |
| mdma, mda, pma | cocaine_dust [compound compressor] mdma. cocaine_powder [compound compressor] mda. cocaine_rock [compound compressor] pma (L16 chains). |
| ketamine | vinegar + de_ionized_water [compound compressor] ammonia. ammonia + de_ionized_water [compound compressor] ketamine_powder. ketamine_powder + glass bottle [crafting] ketamine_vial. |
| bath_salts | lava + water bucket [flask] obsidian_bottle [crafting] obsidian_dust. |
| two_cb | mescaline + phosphorus [compound compressor] two_cb (L16), or the new rose chain in 5.2. |

### 5.2 New synthetic chains (owner-approved, `synthetic-chains-approved.md`)

| Product | Chain | New items |
|---|---|---|
| Shared materials | psych_ore [mortar and pestle] psych_dust. Distilled mash fluid + glass bottle [distillery output, then crafting] sunshine_spirit. A closing reality rift drops rift_salt (chance). | psych_dust, sunshine_spirit, rift_salt |
| Crystal Meth | psych_dust + sunshine_spirit (+ glass pane, R24) [mixing table] glassmelt_base [bunsen burner] shard_slurry [tray] crystal_meth. | glassmelt_base, shard_slurry, crystal_meth |
| Fentanyl | rift_salt + psych_dust [compound extractor] void_paste [compound compressor] fentanyl_powder. | void_paste, fentanyl_powder |
| PCP | psych_dust + sunshine_spirit (+ feather, R24) [mixing table] angel_wash. angel_wash + weed_joint [crafting] wet_joint. angel_wash [drying table] angel_dust. | angel_wash, wet_joint, angel_dust |
| 25B-NBOMe | psych_dust + ink sac [mixing table] bitter_ink. bitter_ink + blotter [crafting] nbome_blotter, or bitter_ink + blotter_sheet [crafting] nbome_blotter_sheet, torn into nbome_blotter tabs (6.1). Tab tooltip: `Bitter. Numbs the tongue.` | bitter_ink, nbome_blotter, nbome_blotter_sheet |
| Flakka | psych_dust + sugar [crafting] fizz_grit [drying table] flakka_gravel. | fizz_grit, flakka_gravel |
| Heroin | opium chain to morphine_bottle (5.1). psych_dust + sunshine_spirit [compound extractor] shade_oil. morphine_bottle + shade_oil [bunsen burner] black_tar. | shade_oil, black_tar |
| 2C-B | psych_dust + rose bush [crafting] rose_dust [compound compressor] two_cb (pink pills). | rose_dust |
| Ketamine | existing chain, unchanged. | none |
| Counterfeit pills | psych_dust + clay ball [compound compressor] pill_binder. pill_binder + fentanyl_powder [compound compressor] perc_30 (laced). pill_binder + oxycodone [compound compressor] perc_30 (genuine). | pill_binder |
| Prescription drugs | not crafted: Dr. Fleur trades and pharmacy loot. | oxycodone, perc_30, valium, xanax, steroids |

## 6. Items

221 items after Plan 3 (198 on R, 11 removed into aliases, 34 new or restored). "Obtain" lists recipe ids (section 9) or the mechanic. "Use" lists the substance use (4.2), recipes that consume it, or the mechanic. Every row has both, except the two exempt lattice crop states.

| Id | Name | R id (alias) | Obtain | Use | Status |
|---|---|---|---|---|---|
| `acacia_barrel` | Acacia Barrel | - | acacia_barrel | machine (barrel) | existing |
| `agave_leaf` | Agave Leaf | - | agave_plant drop (worldgen patch) | in fluids/holder_with_agave_juice, fluids/mash_table_with_agave | existing |
| `ammonia` | Ammonia | - | compound_compressor/ammonia | in compound_compressor/diethylamine, compound_compressor/ketamine_powder | existing |
| `angel_dust` | Angel Dust | - | drying_table/angel_dust | dose: pcp common | new |
| `angel_wash` | Angel Wash | - | mixing/angel_wash | in wet_joint, drying_table/angel_dust | new |
| `ayahuasca` | Ayahuasca | - | ayahuasca | dose: ayahuasca strong | changed: drinkable brew (issue #2) |
| `ayahuasca_block` | Ayahuasca | - | ayahuasca vine drop (jungle worldgen, restored L16) | place (vine); ayahuasca brew; in ayahuasca | existing |
| `bag_o_vomit` | Bag of Vomit | - | vomit while holding paper_bag | existing SuspiciousItem behaviour (eat: nausea) | existing |
| `bark_solution_1` | Bark Solution (Stage 1) | - | bark_solution_1 | in bark_solution_2 | existing |
| `bark_solution_2` | Bark Solution (Stage 2) | - | bark_solution_2 | in bark_solution_3 | existing |
| `bark_solution_3` | Bark Solution (Stage 3) | - | bark_solution_3 | in fridge/bark_solution_4 | existing |
| `bark_solution_4` | Bark Solution (Stage 4) | - | fridge/bark_solution_4 | in bark_solution_5 | existing |
| `bark_solution_5` | Bark Solution (Stage 5) | - | bark_solution_5 | in fridge/dmt | existing |
| `belladonna_berries` | Belladonna Berries | - | belladonna drop (dark forest) | dose: atropine common; in belladonna_seeds | existing |
| `belladonna_leaf` | Belladonna Leaf | - | belladonna drop | in drying_table/dried_belladonna | existing |
| `belladonna_seeds` | Belladonna Seeds | - | belladonna_seeds | plant; in fluids/holder_with_belladonna_extract | existing |
| `birch_barrel` | Birch Barrel | - | birch_barrel | machine (barrel) | existing |
| `bitter_ink` | Bitter Ink | - | mixing/bitter_ink | in nbome_blotter, nbome_blotter_sheet | new |
| `black_tar` | Black Tar | - | bunsen_burner/black_tar | dose: heroin strong | new |
| `blotter` | Blotter Paper | - | blotter | in lsd_blotter, orangesunshine_blotter, nbome_blotter | existing |
| `blotter_sheet` | Blotter Sheet | - | blotter_sheet | print with a substance (6.1); in lsd_blotter_sheet, orangesunshine_blotter_sheet, nbome_blotter_sheet | new |
| `bong` | Bong | - | bong, bong_fill | dose: cannabis light, nicotine light (+9); smoke the off-hand item; in bong_fill; holds water (16.5): filled by using it on water like a glass bottle or by bong_fill, empty after `bong_water_uses` rips, cannot be smoked empty; filled/empty sprite follows the water | changed (water level) |
| `bottle` | Bottle | - | bottle | fluid container (drinks) | existing |
| `bottle_rack` | Bottle Rack | - | bottle_rack | storage block | existing |
| `brown_shrooms` | Brown Magic Mushrooms | `brown_magic_mushrooms` | brown_shrooms crop drop; worldgen; drying table; drying_table/brown_shrooms | dose: psilocybin light; in drying_table/dried_brown_shrooms | changed (id); block restored, edible |
| `bunsen_burner` | Bunsen Burner | - | bunsen_burner | machine | changed: machine |
| `cake_bar` | Cake Bar | - | cake_bar | dose: cannabis common; vape | existing |
| `cigar` | Cigar | - | cigar | dose: nicotine common | existing |
| `cigarette` | Cigarette | - | cigarette | dose: nicotine light | existing |
| `coca_leaf` | Coca Leaves | `coca_leaves` | coca crop drop; dealer trade | in coca_mulch, coca_seeds, drying_table/coca_leaves (+1) | changed (id) |
| `coca_mulch` | Coca Mulch | - | coca_mulch | in cocaine_dust | existing |
| `coca_seeds` | Coca Seeds | - | coca_seeds | plant | existing |
| `cocaine_dust` | Cocaine Dust | - | cocaine_dust | dose: cocaine light; in cocaine_powder, compound_compressor/mdma | existing |
| `cocaine_powder` | Cocaine Powder | - | cocaine_powder | dose: cocaine common; in cocaine_rock, cocaine_syringe, coke_cake (+2) | existing |
| `cocaine_rock` | Cocaine Rock | - | cocaine_rock | dose: cocaine strong; in compound_compressor/pma | changed: smokable in bong and pipe |
| `cocaine_syringe` | Cocaine Syringe | - | cocaine_syringe | dose: cocaine strong | changed: applies cocaine |
| `codeine` | Codeine | - | compound_compressor/codeine | dose: codeine common | existing |
| `coffea_cherries` | Coffea Cherries | - | coffea crop drop | in coffea_cherries_to_coffee_beans | existing |
| `coffee_beans` | Coffee Beans | - | coffea_cherries_to_coffee_beans | dose: caffeine threshold; in fluids/holder_with_caffeine, fluids/holder_with_coffee | changed: edible (threshold caffeine) |
| `coke_cake` | Cocaine Cake | - | coke_cake | dose: cocaine light | existing |
| `compound_compressor` | Compound Compressor | - | compound_compressor | machine | changed: machine restored |
| `compound_extractor` | Compound Extractor | - | compound_extractor | machine | changed: machine restored |
| `crystal_meth` | Crystal Meth | - | tray/crystal_meth | dose: methamphetamine strong, methamphetamine common | new |
| `cut_poppy` | Cut Poppy | - | shears on a vanilla poppy (L16 mechanic) | place; harvest opium with bottles | existing |
| `dark_oak_barrel` | Dark Oak Barrel | - | dark_oak_barrel | machine (barrel) | existing |
| `de_ionized_water` | De-ionized Water | - | de_ionized_water | in bark_solution_1, dissolved_ergopeptines, eth_hcl (+5) | existing |
| `defat_ergot` | Defatted Ergot Solution | - | defat_ergot | in compound_extractor/ergot_alkaloids | existing |
| `diethylamine` | Diethylamine | - | compound_compressor/diethylamine | in compound_compressor/orangesunshine_bottle, compound_compressor/lsd_bottle | existing |
| `dissolved_ergopeptines` | Dissolved Ergopeptines Solution | - | dissolved_ergopeptines | in dissolved_ergopeptines_acid, compound_compressor/ergopeptine_crystals | existing |
| `dissolved_ergopeptines_acid` | Dissolved Ergopeptines Acid Solution | - | dissolved_ergopeptines_acid, mixing/dissolved_ergopeptines_acid | in lysergic_acid_from_ergopeptines | changed: leads to lysergic acid |
| `distillery` | Distillery | - | distillery | machine | existing |
| `dmt` | DMT | - | fridge/dmt | dose: dmt strong, dmt heavy; in 5_meo_dmt | existing |
| `dmt_5_meo` | 5-MeO-DMT | - | 5_meo_dmt | dose: 5_meo_dmt strong, 5_meo_dmt heavy | changed: applies 5_meo_dmt |
| `dried_belladonna_leaf` | Dried Belladonna Leaf | - | drying_table/dried_belladonna | dose: atropine common | existing |
| `dried_brown_shrooms` | Dried Brown Mushrooms | - | drying_table/dried_brown_shrooms | dose: psilocybin common | existing |
| `dried_coca_leaves` | Dried Coca Leaves | - | drying_table/coca_leaves | dose: cocaine threshold | changed: chewable |
| `dried_jimsonweed_leaf` | Dried Jimsonweed Leaf | - | drying_table/dried_jimsonweed | dose: atropine light | existing |
| `dried_kratom` | Dried Kratom | - | drying_table/kratom_leaves | in mortar_pestle/kratom_powder | existing |
| `dried_peyote` | Dried Peyote | - | drying_table/dried_peyote | dose: mescaline common; in fluids/holder_with_peyote_juice, peyote_joint | existing |
| `dried_red_shrooms` | Dried Red Mushrooms | - | drying_table/dried_red_shrooms | dose: psilocybin common | existing |
| `dried_salvia` | Dried Salvia | - | drying_table/salvia_leaves | dose: salvia common; in compound_extractor/salvia_extract | existing |
| `dried_tobacco` | Dried Tobacco | - | drying_table/tabacco_leaves | dose: nicotine light; in cigar, cigarette, harmonium | existing |
| `dried_weed_bud` | Dried Cannabis Buds | `dried_cannabis_buds` | drying_table/dried_cannabis_buds | dose: cannabis light; in compound_compressor, hash_muffin, joint (+1) | changed (id) |
| `dried_weed_leaf` | Dried Cannabis Leaf | `dried_cannabis_leaf` | drying_table/dried_cannabis_leaf | dose: cannabis threshold | changed (id); smokable |
| `drying_table` | Drying Table | - | drying_table | machine | existing |
| `ergopeptine_crystals` | Ergopeptine Crystals | - | compound_compressor/ergopeptine_crystals | in mixing/dissolved_ergopeptines_acid | changed: leads to lysergic acid |
| `ergopeptines` | Ergopeptines Solutions | - | compound_extractor/ergopeptines | in dissolved_ergopeptines | existing |
| `ergorot_infected_wheat` | Ergot Fungus | `ergot` | mature wheat or rye drop (1 in 20, L16); recipe; ergot | in mortar_pestle/ergot_powder, compound_extractor/ergotamine | changed (id); also drops from wheat and rye |
| `ergot_alkaloids` | Ergot Alkaloids Solution | - | compound_extractor/ergot_alkaloids | in neutral_ergot_alkaloids | existing |
| `ergot_powder` | Ergot Fungus Powder | - | mortar_pestle/ergot_powder | in defat_ergot | existing |
| `ergotamine` | Ergotamine | - | compound_extractor/ergotamine | in lysergic_acid | existing |
| `eth_hcl` | Ethanol HCL Solution | - | eth_hcl | in defat_ergot | existing |
| `fentanyl_powder` | Fentanyl Powder | - | compound_compressor/fentanyl_powder | dose: fentanyl heavy; in compound_compressor/perc_30_laced | new |
| `filled_bowl` | Filled Bowl | - | fill a bowl from a fluid machine | drink | existing |
| `filled_bucket` | Filled Bucket | - | fill a bucket from a fluid machine | pour | existing |
| `filled_glass_bottle` | Filled Glass Bottle | - | fill a glass bottle from a fluid machine | drink | existing |
| `fizz_grit` | Fizz Grit | - | fizz_grit | in drying_table/flakka_gravel | new |
| `flakka_gravel` | Flakka Gravel | - | drying_table/flakka_gravel | dose: flakka common | new |
| `flask` | Flask | - | flask | in distillery | existing |
| `fridge` | Fridge | - | fridge | machine | changed: machine restored |
| `fruiting_juniper_leaves` | Fruiting Juniper Leaves | - | shears on fruiting juniper leaves | building; drops berries | existing |
| `furosemide` | Furosemide | - | compound_extractor/furosemide | inject: flushes oral doses still in the stomach (4.7) | existing |
| `glass_chalice` | Chalice | - | glass_chalice | drink container; placeable | existing |
| `glassmelt_base` | Glassmelt Base | - | mixing/glassmelt_base | in bunsen_burner/shard_slurry | new |
| `harmonium` | Harmonium | - | harmonium | eat (harmonium state) | existing |
| `hash_muffin` | Hash Muffin | - | hash_muffin | dose: cannabis common | existing |
| `hop_cones` | Hop Cones | - | hop crop drop; farmer trade | in fluids/mash_table_with_wheat_hop | existing |
| `hop_seeds` | Hop Seeds | - | hop crop drop; farmer trade | plant | existing |
| `jimsonweed_leaf` | Jimsonweed Leaf | - | jimsonweed drop (jungle) | in drying_table/dried_jimsonweed | existing |
| `jimsonweed_seed_pod` | Jimsonweed Seed Pod | - | jimsonweed drop | in jimsonweed_seeds | existing |
| `jimsonweed_seeds` | Jimsonweed Seeds | - | jimsonweed_seeds | plant; in fluids/holder_with_jimsonweed_extract | existing |
| `jolly_rancher` | Jolly Rancher | - | jolly_rancher | eat (sugar rush, game-only state) | existing |
| `jungle_barrel` | Jungle Barrel | - | jungle_barrel | machine (barrel) | existing |
| `juniper_berries` | Juniper Berries | - | fruiting_juniper_leaves drop | in fluids/mash_table_with_juniper | existing |
| `juniper_boat` | Juniper Boat | - | juniper_boat | in juniper_chest_boat | existing |
| `juniper_button` | Juniper Button | - | juniper_button | building | existing |
| `juniper_chest_boat` | Juniper Chest Boat | - | juniper_chest_boat | boat | existing |
| `juniper_door` | Juniper Door | - | juniper_door | building | existing |
| `juniper_fence` | Juniper Fence | - | juniper_fence | building | existing |
| `juniper_fence_gate` | Juniper Fence Gate | - | juniper_fence_gate | building | existing |
| `juniper_hanging_sign` | Juniper Hanging Sign | - | recipe (new); juniper_hanging_sign | sign | existing |
| `juniper_leaves` | Juniper Leaves | - | shears on juniper_leaves | building | existing |
| `juniper_log` | Juniper Log | - | juniper tree (worldgen fixed, 11) | in juniper_planks, juniper_wood | existing |
| `juniper_planks` | Juniper Planks | - | juniper_planks | in juniper_boat, juniper_button, juniper_door (+7) | existing |
| `juniper_pressure_plate` | Juniper Pressure Plate | - | juniper_pressure_plate | building | existing |
| `juniper_sapling` | Juniper Sapling | - | juniper_leaves drop | plant | existing |
| `juniper_sign` | Juniper Sign | - | juniper_sign | sign | existing |
| `juniper_slab` | Juniper Slab | - | juniper_slab | building | existing |
| `juniper_stairs` | Juniper Stairs | - | juniper_stairs | building | existing |
| `juniper_trapdoor` | Juniper Trapdoor | - | juniper_trapdoor | building | existing |
| `juniper_wood` | Juniper Wood | - | juniper_wood | building | existing |
| `kava_root` | Kava Root | - | wild `kava_plant` drop (jungle worldgen patch) | dose: kava light (chew) | new |
| `ketamine_powder` | Ketamine Powder | - | compound_compressor/ketamine_powder | dose: ketamine common; in ketamine_vial | existing |
| `ketamine_vial` | Ketamine Vial | - | ketamine_vial | dose: ketamine strong | existing |
| `kratom_leaves` | Kratom Leaves | - | kratom crop drop | in drying_table/kratom_leaves, kratom_seeds | existing |
| `kratom_powder` | Kratom Powder | - | mortar_pestle/kratom_powder | dose: kratom common | existing |
| `kratom_seeds` | Kratom Seeds | - | kratom_seeds | plant | existing |
| `lattice` | Lattice | - | lattice | place (crop support) | existing |
| `lsa_blotter` | LSA Blotter | - | lsa_blotter | dose: lsa common | changed: applies lsa |
| `lsd_blotter` | LSD Blotter (LSD-25) | - | tear from lsd_blotter_sheet (6.1); lsd_blotter | dose: lsd common | existing |
| `lsd_blotter_sheet` | LSD Blotter Sheet | - | lsd_blotter_sheet | sneak + use: tear off one lsd_blotter (6.1) | new |
| `lsd_bottle` | Lysergic Acid Diethylamide (LSD25) | `lsd25` | compound_compressor/lsd_bottle | dose: lsd heavy; in lsd_blotter, orange_sunshine, compound_compressor/orangesunshine_bottle (+1) | changed (id) |
| `lysergic_acid` | Lysergic Acid | - | lysergic_acid, lysergic_acid_from_ergopeptines | in compound_compressor/lsd_bottle | existing |
| `manganese_dioxide` | Manganese Dioxide | - | pyrolusite ore drop (loot restored) | in mortar_pestle/maganese_dioxide_powder | existing |
| `manganese_dioxide_powder` | Manganese Dioxide Powder | - | mortar_pestle/maganese_dioxide_powder | in purple_glass_from_manganese | changed: tints glass |
| `mash_tub` | Mash Tub | - | mash_tub | machine | existing |
| `mda` | MDA | - | compound_compressor/mda | dose: mda common | existing |
| `mdma` | MDMA | - | compound_compressor/mdma | dose: mdma common; in compound_compressor/codeine | existing |
| `mescaline` | Mescaline | - | compound_extractor/mescaline, compound_extractor/mescaline_from_san_pedro | dose: mescaline strong; in mescaline_tea, compound_compressor/two_cb | existing |
| `mescaline_tea` | Mescaline Tea | - | mescaline_tea | dose: mescaline common | existing |
| `mixing_table` | Mixing Table | - | mixing_table | machine | changed: 3 inputs |
| `morning_glory` | Morning Glory | - | morning_glory crop drop | in morning_glory_to_seeds | existing |
| `morning_glory_lattice` | Morning Glory Lattice | - | creative only (crop state of lattice; exempt) | place | existing |
| `morning_glory_seeds` | Morning Glory Seeds | - | morning_glory_to_seeds | plant on lattice | existing |
| `morphine_bottle` | Morphine Bottle | - | morphine_bottle | dose: morphine common; in morphine_syringe, bunsen_burner/black_tar | existing |
| `morphine_syringe` | Morphine Syringe | - | morphine_syringe | dose: morphine strong | changed: applies morphine |
| `mortar_pestle` | Mortar & Pestle | - | mortar_pestle | machine | existing |
| `mushroom_cubensis` | Psilocybe Cubensis | - | worldgen (swamp, dark forest) | dose: psilocybin light; in compound_extractor/psilocybin | new |
| `naloxone` | Narcan (naloxone) | - | compound_extractor/naloxone | inject: clears opioids (4.7) | existing |
| `nbome_blotter` | 25B Blotter | - | tear from nbome_blotter_sheet (6.1); nbome_blotter | dose: 25b_nbome common | new |
| `nbome_blotter_sheet` | 25B Blotter Sheet | - | nbome_blotter_sheet | sneak + use: tear off one nbome_blotter (6.1) | new |
| `neutral_ergot_alkaloids` | Neutral Ergot Alkaloids Solution | - | neutral_ergot_alkaloids | in compound_extractor/ergopeptines | existing |
| `nic` | Nicotine | - | compound_extractor/nic | dose: nicotine common; in sourin_air | changed: drinkable (issue #1) |
| `oak_barrel` | Oak Barrel | - | oak_barrel | machine (barrel) | existing |
| `obsidian_bottle` | Obsidian Bottle | - | obsidian_bottle | in obsidian_dust | existing |
| `obsidian_dust` | Obsidian Dust | - | obsidian_dust | dose: bath_salts common; in fluids/holder_with_bath_salts, obsidian_dust_to_obsidian | existing |
| `opium_bottle_0` | Opium Bottle (Empty) | - | glass bottle on a mature cut_poppy (L16 mechanic) | in fridge/opium_bottle_1 | existing |
| `opium_bottle_1` | Opium Bottle (Small) | - | fridge/opium_bottle_1 | in fridge/opium_bottle_2 | existing |
| `opium_bottle_2` | Opium Bottle (Medium) | - | fridge/opium_bottle_2 | in fridge/opium_bottle_3 | existing |
| `opium_bottle_3` | Opium Tincture | - | fridge/opium_bottle_3 | dose: opium common; in morphine_bottle, opium_pipe, compound_extractor/naloxone | existing |
| `opium_pipe` | Opium Pipe | - | opium_pipe | dose: opium common; smoke | existing |
| `orangesunshine_blotter` | OrangeSunshine Blotter (ALD52) | - | tear from orangesunshine_blotter_sheet (6.1); orangesunshine_blotter | dose: ald52 common | changed: applies ald52 |
| `orangesunshine_blotter_sheet` | OrangeSunshine Blotter Sheet | - | orangesunshine_blotter_sheet | sneak + use: tear off one orangesunshine_blotter (6.1) | new |
| `orangesunshine_bottle` | 1-acetyl-LSD (ALD52) | `ald52` | orange_sunshine, compound_compressor/orangesunshine_bottle | dose: ald52 heavy; in orangesunshine_blotter, orangesunshine_blotter_sheet | changed (id); applies ald52 |
| `oxycodone` | Oxycodone | - | Dr. Fleur trade; pharmacy loot | dose: oxycodone common; in compound_compressor/perc_30 | new |
| `paper_bag` | Empty Paper Bag | - | paper_bag | vomit into it (no mess) | existing |
| `perc_30` | PERC-30 | - | compound compressor; Dr. Fleur; dealer (counterfeit); pharmacy loot; compound_compressor/perc_30_laced, compound_compressor/perc_30 | dose: oxycodone common | new |
| `peyote` | Peyote | - | peyote_plant drop; dealer trade | dose: mescaline light; in drying_table/dried_peyote, compound_extractor/mescaline, peyote_seeds | changed: edible, no longer places the plant |
| `peyote_joint` | Peyote Joint | - | peyote_joint | dose: mescaline light | existing |
| `peyote_seeds` | Peyote Seeds | - | peyote_seeds | plant (peyote_plant) | restored |
| `phosphorus` | Phosphorus | - | phosphorus | in compound_compressor/two_cb | existing |
| `pill_binder` | Pill Binder | - | compound_compressor/pill_binder | in compound_compressor/perc_30_laced, compound_compressor/perc_30 | new |
| `pma` | PMA | - | compound_compressor/pma | dose: pma common | existing |
| `psilocybin` | Psilocybin | - | compound_extractor/psilocybin | dose: psilocybin strong | new |
| `psych_dust` | Psych Dust | - | mortar_pestle/psych_dust | in mixing/glassmelt_base, compound_extractor/void_paste, mixing/angel_wash (+5) | new |
| `psych_ingot` | Psych Ingot | - | psych_ingot | in compound_compressor, compound_extractor | existing |
| `psych_ore` | Psych Ore | - | psych_ore worldgen (restored, 11) | in psych_ingot, mortar_pestle/psych_dust | changed: worldgen restored |
| `red_shrooms` | Red Magic Mushrooms | `red_magic_mushrooms` | red_shrooms crop drop; worldgen; drying table; drying_table/red_shrooms | dose: psilocybin light; in drying_table/dried_red_shrooms | changed (id); block restored, edible |
| `rift_jar` | Rift Jar | - | rift_jar | place (rift jar) | existing |
| `rift_salt` | Rift Salt | - | reality rift closes (chance, config `riftSaltDropChance`) | in compound_extractor/void_paste | new |
| `rig` | Rig | - | rig, rig_fill | dose: cannabis strong, dmt heavy (+1); dab the off-hand item; in rig_fill; holds water (16.5) like the bong | changed (water level) |
| `rolling_paper` | Rolling Paper | - | rolling_paper | joints, cigarettes, cigars; in weed_joint, cigarette, cigar (+1) | changed: used by joints and cigarettes |
| `root_bark` | Root Bark | - | root_bark | in ayahuasca, bark_solution_1 | existing |
| `rose_dust` | Rose Dust | - | rose_dust | in compound_compressor/two_cb_from_rose_dust | new |
| `rye` | Rye | - | rye_crop drop | in rye_seed | new |
| `rye_seed` | Rye Seeds | - | rye_seed | plant (rye_crop) | new |
| `salt` | Salt | - | salt_deposit drop (loot restored) | in mortar_pestle/salt_powder | existing |
| `salt_powder` | Salt Powder | - | mortar_pestle/salt_powder | in leather_from_salt | changed: cures leather |
| `salvia_extract` | Salvia Extract | - | compound_extractor/salvia_extract | dose: salvia strong | existing |
| `salvia_leaves` | Salvia Leaves | - | salvia crop drop | dose: salvia light; in drying_table/salvia_leaves, salvia_seeds | changed: chewable |
| `salvia_seeds` | Salvia Seeds | - | salvia_seeds | plant | existing |
| `san_pedro` | San Pedro | - | san_pedro_plant drop | dose: mescaline light; in san_pedro_seeds, compound_extractor/mescaline_from_san_pedro | existing |
| `san_pedro_plant` | San Pedro | - | shears on a mature San Pedro plant (cutting) | place (replant cutting) | existing |
| `san_pedro_seeds` | San Pedro Seeds | - | san_pedro_seeds | plant | existing |
| `shade_oil` | Shade Oil | - | compound_extractor/shade_oil | in bunsen_burner/black_tar | new |
| `shard_slurry` | Shard Slurry | - | bunsen_burner/shard_slurry | in tray/crystal_meth | new |
| `shot_glass` | Shot Glass | - | shot_glass | drink container | existing |
| `smoking_pipe` | Pipe | - | pipe, smoking_pipe | dose: cannabis light, nicotine light (+9); smoke the off-hand item; in opium_pipe | existing |
| `sodium_hydroxide` | Sodium Hydroxide | - | sodium_hydroxide | in bark_solution_5, neutral_ergot_alkaloids, compound_extractor/furosemide | existing |
| `sourin_air` | Sourin Air | - | sourin_air | dose: nicotine light | existing |
| `spruce_barrel` | Spruce Barrel | - | spruce_barrel | machine (barrel) | existing |
| `steroids` | Steroids | - | Dr. Fleur trade; pharmacy loot | dose: steroids common | new |
| `stone_cup` | Cup | - | stone_cup | drink container | existing |
| `strainer` | Strainer | - | strainer | recipes; in bark_solution_3, lysergic_acid, root_bark (+1) | existing |
| `stripped_juniper_log` | Stripped Juniper Log | - | axe on juniper_log | building; hanging sign; in juniper_hanging_sign, stripped_juniper_wood | existing |
| `stripped_juniper_wood` | Stripped Juniper Wood | - | axe on juniper_wood; recipe; stripped_juniper_wood | building | existing |
| `sulfur` | Sulfur | - | sulfur_ore drop (loot restored) | in mortar_pestle/sulfur_powder | existing |
| `sulfur_powder` | Sulfur Powder | - | mortar_pestle/sulfur_powder | in gunpowder_from_sulfur | changed: makes gunpowder |
| `sunshine_spirit` | Sunshine Spirit | - | sunshine_spirit_wheat, sunshine_spirit_potato, sunshine_spirit_sugar_cane | in mixing/glassmelt_base, mixing/angel_wash, compound_extractor/shade_oil | new |
| `syringe` | Syringe | - | syringe | injections; in cocaine_syringe, morphine_syringe, compound_extractor/furosemide (+1) | existing |
| `tobacco` | Tobacco Leaf | - | tobacco_plant crop drop | in drying_table/tabacco_leaves, tobacco_seeds, compound_extractor/nic | existing |
| `tobacco_seeds` | Tobacco Seeds | - | tobacco_seeds | plant | existing |
| `tomato` | Tomato | - | fluids/mash_table_with_tomato | in fluids/mash_table_with_tomato, tomato_seeds | existing |
| `tomato_leaf` | Tomato Leaf | - | tomatoes crop drop | compost | changed: compostable |
| `tomato_seeds` | Tomato Seeds | - | tomato_seeds | plant | existing |
| `tray` | Tray | - | tray | machine | changed: machine |
| `two_cb` | 2C-B | - | compound_compressor/two_cb, compound_compressor/two_cb_from_rose_dust | dose: two_cb common | existing |
| `valium` | Valium | - | Dr. Fleur trade; pharmacy loot | dose: diazepam common | new |
| `vinegar` | Vinegar | - | vinegar | in bark_solution_1, eth_hcl, sodium_hydroxide (+1) | existing |
| `void_paste` | Void Paste | - | compound_extractor/void_paste | in compound_compressor/fentanyl_powder | new |
| `vomit` | Vomit | - | vomiting (nausea from intensity 0.5) | compost | changed: compostable |
| `weed_bud` | Cannabis Buds | `cannabis_buds` | weed crop drop; ShmokeStackz trade | in compound_extractor, drying_table/dried_cannabis_buds | changed (id) |
| `weed_extract` | Weed Extract | - | compound_extractor/weed_extract | dose: cannabis strong; in cake_bar | changed: edible (issue #1) |
| `weed_joint` | Joint | `joint` | joint | dose: cannabis light; in wet_joint | changed (id) |
| `weed_leaf` | Cannabis Leaf | `cannabis_leaf` | weed crop drop; dealer and ShmokeStackz trade | in drying_table/dried_cannabis_leaf, fluids/holder_with_cannabis_tea, weed_seeds | changed (id) |
| `weed_seeds` | Cannabis Seeds | `cannabis_seeds` | weed_seeds | plant (weed crop) | changed (id) |
| `wet_joint` | Wet Joint | - | wet_joint | dose: pcp common | new |
| `wine_grape_lattice` | Wine Grape Lattice | - | creative only (crop state of lattice; exempt) | place | existing |
| `wine_grapes` | Wine Grapes | - | wine_grape_lattice crop drop; farmer trade | eat; mash (#grapes) | existing |
| `wooden_mug` | Mug | - | wooden_mug | drink container; placeable | existing |
| `xanax` | Xanax | - | Dr. Fleur trade; pharmacy loot | dose: alprazolam common | new |

Removed items (old id becomes an alias, spec section 4):

| Old id | Alias target | Reason |
|---|---|---|
| `psych_axe` | `psych_ingot` | no tools |
| `psych_boots` | `psych_ingot` | no armor |
| `psych_chest` | `psych_ingot` | no armor |
| `psych_helmet` | `psych_ingot` | no armor |
| `psych_hoe` | `psych_ingot` | no tools |
| `psych_leggings` | `psych_ingot` | no armor |
| `psych_pic` | `psych_ingot` | no tools |
| `psych_shovel` | `psych_ingot` | no tools |
| `psych_sword` | `psych_ingot` | no weapons |
| `molotov_cocktail` | `bottle` | no weapons |
| `iron_drying_table` | `drying_table` | merged machine |

`ayahuasca`, `peyote`, `red_shrooms` and `brown_shrooms` items keep their ids but change behaviour (judgment calls 6 to 8). Written how-to books are vanilla `minecraft:written_book` items (section 12).

### 6.1 Blotter sheets (owner addition 2026-12-03)

Blotters come as perforated sheets, like real blotter art. Judgment call 24 records the choices made here.

- `blotter_sheet` is a blank, perforated 4x4 sheet of 16 tabs. Recipe `blotter_sheet`: three paper in a row. It stacks to 64. It has no tab count and cannot be torn.
- A printed sheet is made by dosing a blank sheet in the crafting grid, the same way a single `blotter` is dosed: `blotter_sheet + lsd_bottle` gives `lsd_blotter_sheet`, `blotter_sheet + orangesunshine_bottle` gives `orangesunshine_blotter_sheet`, and `bitter_ink + blotter_sheet` gives `nbome_blotter_sheet` (the 25B-NBOMe sheet).
- Tearing: sneak + use on a printed sheet tears off one tab. The tab goes into the inventory, or drops at the player when the inventory is full. Use without sneak tears nothing and shows the action-bar hint `Sneak and use to tear off a tab`. The crafting-recipe option was not picked: a vanilla crafting remainder cannot hand back a sheet with one tab less, and tearing in the hand needs no crafting table.
- Tabs: `lsd_blotter_sheet` gives `lsd_blotter`, `orangesunshine_blotter_sheet` gives `orangesunshine_blotter`, and `nbome_blotter_sheet` gives `nbome_blotter`. One tab is a common dose (4.2). The plain `blotter` stays the blank single tab.
- Data component `orangesunshine:blotter_tabs` (integer 0 to 16) holds the tabs left. Printed sheets have 16 as a default component, so crafted, creative and loot sheets are full. Tearing the last tab removes the sheet. Printed sheets stack to 1.
- Model (owner, 2026-12-03): one visible tab square per use. `<id>_tabs_16` to `<id>_tabs_1` show exactly the tabs left; each tear removes one square, bottom-right first, row by row right-to-left, bottom row upward. Tearing the last tab consumes the sheet. The item definition is a vanilla `minecraft:range_dispatch` on `minecraft:custom_model_data` index 0. The sheet writes its tab count into `custom_model_data` together with `blotter_tabs`, so no loader-specific model property is needed.
- A sheet is not a dose source. It has no `consumable` component and cannot be eaten whole. Its tooltip shows the tear hint, not a count (content rule, section 1).
- Art names: `blotter_sheet`, `lsd_blotter_sheet_tabs_16` to `_tabs_1`, `orangesunshine_blotter_sheet_tabs_16` to `_tabs_1`, `nbome_blotter_sheet_tabs_16` to `_tabs_1`, and the single tab `nbome_blotter`.
- Sheet art (owner references, 2026-12-03): `lsd_blotter_sheet` is a Bicycle Day homage (blue sky with yellow crescent moon top-left, red sky with black-rayed sun top-right, white snowy peak, green mountains, a small white rider on a black bicycle); `orangesunshine_blotter_sheet` is a red-brown sun face with flame rays on yellow-orange paper. Original pixel drawings in that style, not traced copies. Faint perforation lines show over the art on every sheet; single tabs keep the approved batch 1 diamond sprites (owner choice).

## 7. Blocks

All 75 R blocks stay (plus 1 new block, `kava_plant`), with these changes. Every block has a loot table after Plan 3, except `glitch` (no drops by design), `mash_tub_edge` and `placed_drink` (drop through their parent).

| Block | Change | Status |
|---|---|---|
| `weed` | R `cannabis`; crop; drops weed_bud, weed_leaf, weed_seeds | changed (id) |
| `tobacco_plant` | R `tobacco`; crop | changed (id) |
| `peyote_plant` | R `peyote`; placed by peyote_seeds; drops peyote; parked loot table restored | changed (id) |
| `ayahuasca` | R `ayahuasca_block`; jungle vine; block item `ayahuasca_block`; parked loot table restored | changed (id) |
| `red_shrooms, brown_shrooms` | crop blocks (L16), placeable by their item, grow on dirt in low light; parked loot tables restored | restored |
| `rye_crop` | crop (1.12.2 assets); drops rye, rye_seed, chance of ergorot_infected_wheat | new |
| `kava_plant` | wild kava plant (jungle); drops `kava_root`; loot table; no crop stages | new |
| `mushroom_cubensis` | mushroom plant; worldgen in swamp and dark forest; drops itself | new |
| `drying_table` | absorbs `iron_drying_table` (alias) | changed |
| `fridge, compound_extractor, compound_compressor` | full block entities with menu, screen and recipe type (section 8) | restored |
| `bunsen_burner, tray` | gain block entities and recipe types for the new chains (section 8) | changed |
| `psych_ore` | worldgen restored (section 11) | restored |
| `sulfur_ore, salt_deposit, pyrolusite, phosphorus_ore` | parked loot tables restored, ores drop their item | changed (bug) |
| `agave_plant, belladonna, jimsonweed, tomatoes, cut_poppy, coke_cake, juniper_wall_hanging_sign, potted_morning_glory` | loot tables added | changed (bug) |
| `san_pedro_plant` | loot table fixed (bug 15.2) | changed (bug) |

## 8. Machines

| Machine | Block entity and menu | Slots | Recipe type | Timing | Status |
|---|---|---|---|---|---|
| `drying_table` | `drying_table` BE + menu | 9 in, 1 out | `orangesunshine:drying` | config `dryingTableTickDuration` (16 min); needs sky light | existing (absorbs iron drying table) |
| `fridge` | `fridge` BE + menu | 9 in, 1 out (L16 layout) | `orangesunshine:fridge` | 1000 ticks per recipe (L16), per-recipe `processingTime` | restored |
| `compound_extractor` | `compound_extractor` BE + menu | 9 in, 1 out | `orangesunshine:compound_extractor` | 1000 ticks (L16) | restored; Dr. Fleur POI |
| `compound_compressor` | `compound_compressor` BE + menu | 9 in, 1 out | `orangesunshine:compound_compressor` | 1000 ticks (L16) | restored |
| `mixing_table` | `mixing_table` BE + menu | 3 in, 1 out (was 1 in) | `orangesunshine:mixing` | 72 ticks | changed (bug 15.6); dealer POI |
| `mortar_pestle` | existing | 1 in, 1 out | `orangesunshine:mortar_pestle_recipe` | 72 ticks | existing |
| `bunsen_burner` | `bunsen_burner` BE + menu | 2 in, 1 out | `orangesunshine:bunsen_burner` | 400 ticks | changed (was decorative) |
| `tray` | `tray` BE + menu | 1 in, 1 out | `orangesunshine:tray` | 600 ticks | changed (was decorative) |
| `mash_tub, barrels, distillery, flask, bottle_rack, placed_drink, rift_jar` | existing | - | existing fluid types | existing | existing |

Machine rules (all four restored machines and the two new ones):

- A recipe matches when the input slots hold every ingredient, in any slot, ignoring empty slots (L16 rule). Extra unrelated items block the match.
- Hoppers insert into input slots from the top and sides and extract from the output slot below (spec Plan 1b `machineHopperRoundTripConservesItems`).
- Progress is saved, so a reload mid-process resumes (Plan 1b `machineSaveLoadMidProcess`).
- Idle machines do not tick work (spec section 3 server cost target): the block entity ticker returns early with no matching recipe.
- Each machine has a JEI, REI and EMI category in Plan 6.

## 9. Recipes

214 recipes after Plan 3 (158 loaded on R, 30 parked). 16 R, parked or L12 recipes are removed or dropped (9.3). Every recipe resolves to a registered type and registered items (GameTest `allRecipesLoad`).

### 9.1 Recipe types

| Type | Machine | Status |
|---|---|---|
| `mc:crafting_shaped, mc:crafting_shapeless, mc:smelting` | vanilla | existing |
| `orangesunshine:drying` | drying table | existing |
| `orangesunshine:mashing` | mash tub | existing |
| `orangesunshine:mortar_pestle_recipe` | mortar and pestle | existing |
| `orangesunshine:mixing` | mixing table | changed (multi-input match) |
| `orangesunshine:fill_receptical, change_receptical, pour_drink, smelting_receptical, shapeless_fluid, crafting_shaped (bottle)` | flask and crafting | existing (bugs 15.5, 15.7) |
| `orangesunshine:fridge` | fridge | restored (L16 `fridge_crafting`) |
| `orangesunshine:compound_extractor` | compound extractor | restored (L16 `compound_extractor_crafting`) |
| `orangesunshine:compound_compressor` | compound compressor | restored (L16 `compound_compressor_crafting`) |
| `orangesunshine:bunsen_burner` | bunsen burner | new |
| `orangesunshine:tray` | tray | new |

Restored machine recipe JSON: `{"type": "orangesunshine:<machine>", "ingredients": [...], "result": {"id": ..., "count": n}, "processingTime": ticks}`. `processingTime` is optional and defaults to the machine timing in section 8.

### 9.2 Recipe table (union of all branches, deduplicated)

| Recipe id | Type | Inputs | Output | Status |
|---|---|---|---|---|
| `5_meo_dmt` | mc:smelting | dmt | dmt_5_meo | existing |
| `acacia_barrel` | mc:crafting_shaped | mc:iron_ingot + 3 mc:acacia_planks + 2 mc:stick | acacia_barrel | existing |
| `ayahuasca` | mc:crafting_shapeless | ayahuasca_block + root_bark + mc:water_bucket + mc:bowl | ayahuasca | changed: output is the drinkable brew (issue #2) |
| `bark_solution_1` | mc:crafting_shapeless | de_ionized_water + vinegar + root_bark | bark_solution_1 | existing |
| `bark_solution_2` | mc:smelting | bark_solution_1 | bark_solution_2 | existing |
| `bark_solution_3` | mc:crafting_shapeless | bark_solution_2 + strainer + mc:glass_bottle | bark_solution_3 | existing |
| `bark_solution_5` | mc:crafting_shapeless | sodium_hydroxide + bark_solution_4 | bark_solution_5 | existing |
| `belladonna_seeds` | mc:crafting_shapeless | belladonna_berries | 6 belladonna_seeds | existing |
| `birch_barrel` | mc:crafting_shaped | mc:iron_ingot + 3 mc:birch_planks + 2 mc:stick | birch_barrel | existing |
| `blotter` | mc:crafting_shapeless | 2 mc:paper | blotter | existing |
| `blotter_sheet` | mc:crafting_shaped | 3 mc:paper | blotter_sheet | new (blotter sheets, 6.1) |
| `bong` | mc:crafting_shaped | mc:glass + mc:glass_bottle | bong | existing |
| `bong_fill` | mc:crafting_shapeless | bong + mc:water_bucket | bong | existing |
| `bottle` | mc:crafting_shaped | 6 #c:glass_blocks | bottle | restored, count 8 -> 1 (max stack 1) |
| `bottle_rack` | mc:crafting_shaped | 5 mc:stick + 4 #mc:planks | bottle_rack | existing |
| `bunsen_burner` | mc:crafting_shaped | mc:flint + mc:iron_ingot + mc:stick | bunsen_burner | existing |
| `bunsen_burner/black_tar` | bunsen_burner | morphine_bottle + shade_oil | black_tar | new (heroin) |
| `bunsen_burner/shard_slurry` | bunsen_burner | glassmelt_base | shard_slurry | new (meth) |
| `cake_bar` | mc:crafting_shaped | weed_extract + 2 mc:iron_ingot | cake_bar | existing |
| `cigar` | mc:crafting_shaped | 6 rolling_paper + 3 dried_tobacco | cigar | changed: paper -> rolling_paper |
| `cigarette` | mc:crafting_shaped | 2 rolling_paper + dried_tobacco | cigarette | changed: paper -> rolling_paper |
| `coca_mulch` | mc:crafting_shapeless | 8 coca_leaf + mc:water_bucket | coca_mulch | changed (ids) |
| `coca_seeds` | mc:crafting_shapeless | coca_leaf | 4 coca_seeds | changed (ids) |
| `cocaine_dust` | mc:smelting | coca_mulch | cocaine_dust | existing |
| `cocaine_powder` | mc:crafting_shaped | 4 cocaine_dust | cocaine_powder | existing |
| `cocaine_rock` | mc:smelting | cocaine_powder | cocaine_rock | existing |
| `cocaine_syringe` | mc:crafting_shapeless | cocaine_powder + syringe + mc:water_bucket | cocaine_syringe | existing |
| `coffea_cherries_to_coffee_beans` | mc:smelting | coffea_cherries | coffee_beans | existing |
| `coke_cake` | mc:crafting_shaped | 3 mc:milk_bucket + 2 cocaine_powder + mc:egg + 3 mc:wheat | coke_cake | existing |
| `compound_compressor` | mc:crafting_shaped | 8 psych_ingot + dried_weed_bud | compound_compressor | changed (ids) |
| `compound_compressor/ammonia` | compound_compressor | de_ionized_water + vinegar | ammonia | restored |
| `compound_compressor/codeine` | compound_compressor | mdma | codeine | restored |
| `compound_compressor/diethylamine` | compound_compressor | ammonia + mc:iron_ingot | diethylamine | restored |
| `compound_compressor/ergopeptine_crystals` | compound_compressor | dissolved_ergopeptines | ergopeptine_crystals | restored |
| `compound_compressor/fentanyl_powder` | compound_compressor | void_paste | fentanyl_powder | new (fentanyl) |
| `compound_compressor/ketamine_powder` | compound_compressor | ammonia + de_ionized_water | ketamine_powder | restored |
| `compound_compressor/lsd_bottle` | compound_compressor | diethylamine + lysergic_acid | lsd_bottle | restored |
| `compound_compressor/mda` | compound_compressor | cocaine_powder | mda | restored |
| `compound_compressor/mdma` | compound_compressor | cocaine_dust | mdma | restored |
| `compound_compressor/orangesunshine_bottle` | compound_compressor | lsd_bottle + diethylamine | orangesunshine_bottle | restored |
| `compound_compressor/perc_30` | compound_compressor | pill_binder + oxycodone | perc_30 | new (genuine press) |
| `compound_compressor/perc_30_laced` | compound_compressor | pill_binder + fentanyl_powder | perc_30 {pill_contents: fentanyl} | new (counterfeit) |
| `compound_compressor/pill_binder` | compound_compressor | psych_dust + mc:clay_ball | pill_binder | new (pill press) |
| `compound_compressor/pma` | compound_compressor | cocaine_rock | pma | restored |
| `compound_compressor/two_cb` | compound_compressor | mescaline + phosphorus | two_cb | restored |
| `compound_compressor/two_cb_from_rose_dust` | compound_compressor | rose_dust | two_cb | new (2C-B) |
| `compound_extractor` | mc:crafting_shaped | 8 psych_ingot + weed_bud | compound_extractor | changed (ids) |
| `compound_extractor/ergopeptines` | compound_extractor | neutral_ergot_alkaloids | ergopeptines | restored |
| `compound_extractor/ergot_alkaloids` | compound_extractor | defat_ergot | ergot_alkaloids | restored |
| `compound_extractor/ergotamine` | compound_extractor | ergorot_infected_wheat | ergotamine | restored |
| `compound_extractor/furosemide` | compound_extractor | sodium_hydroxide + de_ionized_water + syringe | furosemide | restored |
| `compound_extractor/mescaline` | compound_extractor | peyote | mescaline | restored |
| `compound_extractor/mescaline_from_san_pedro` | compound_extractor | san_pedro | mescaline | restored |
| `compound_extractor/naloxone` | compound_extractor | opium_bottle_3 + syringe | naloxone | restored |
| `compound_extractor/nic` | compound_extractor | tobacco | nic | restored |
| `compound_extractor/psilocybin` | compound_extractor | mushroom_cubensis | psilocybin | new (1.12.2 assets) |
| `compound_extractor/salvia_extract` | compound_extractor | dried_salvia | salvia_extract | restored |
| `compound_extractor/shade_oil` | compound_extractor | psych_dust + sunshine_spirit | shade_oil | new (heroin); machine assigned (approved list names none) |
| `compound_extractor/void_paste` | compound_extractor | rift_salt + psych_dust | void_paste | new (fentanyl) |
| `compound_extractor/weed_extract` | compound_extractor | dried_weed_bud | weed_extract | restored |
| `dark_oak_barrel` | mc:crafting_shaped | mc:iron_ingot + 3 mc:dark_oak_planks + 2 mc:stick | dark_oak_barrel | existing |
| `de_ionized_water` | mc:smelting | mc:water_bucket | de_ionized_water | existing |
| `defat_ergot` | mixing | ergot_powder + eth_hcl | defat_ergot | existing |
| `dissolved_ergopeptines` | mixing | ergopeptines + de_ionized_water | dissolved_ergopeptines | existing |
| `dissolved_ergopeptines_acid` | mc:smelting | dissolved_ergopeptines | dissolved_ergopeptines_acid | existing |
| `distillery` | mc:crafting_shaped | 2 mc:copper_ingot + flask | distillery | existing |
| `drying_table` | mc:crafting_shaped | 8 #mc:planks + mc:daylight_detector | drying_table | existing |
| `drying_table/angel_dust` | drying | angel_wash | angel_dust | new (PCP) |
| `drying_table/brown_shrooms` | drying | mc:brown_mushroom | 3 brown_shrooms | changed: output brown_shrooms (id) |
| `drying_table/coca_leaves` | drying | coca_leaf | 3 dried_coca_leaves | changed (ids) |
| `drying_table/dried_belladonna` | drying | belladonna_leaf | 3 dried_belladonna_leaf | existing |
| `drying_table/dried_brown_shrooms` | drying | brown_shrooms | dried_brown_shrooms | restored, type drying_table_crafting -> drying |
| `drying_table/dried_cannabis_buds` | drying | weed_bud | 3 dried_weed_bud | changed (ids) |
| `drying_table/dried_cannabis_leaf` | drying | weed_leaf | 3 dried_weed_leaf | changed (ids) |
| `drying_table/dried_jimsonweed` | drying | jimsonweed_leaf | 3 dried_jimsonweed_leaf | existing |
| `drying_table/dried_peyote` | drying | peyote | 3 dried_peyote | existing |
| `drying_table/dried_red_shrooms` | drying | red_shrooms | dried_red_shrooms | restored, type drying_table_crafting -> drying |
| `drying_table/flakka_gravel` | drying | fizz_grit | flakka_gravel | new (flakka) |
| `drying_table/kratom_leaves` | drying | kratom_leaves | 2 dried_kratom | existing |
| `drying_table/red_shrooms` | drying | mc:red_mushroom | 3 red_shrooms | changed: output red_shrooms (id) |
| `drying_table/salvia_leaves` | drying | salvia_leaves | 2 dried_salvia | existing |
| `drying_table/tabacco_leaves` | drying | tobacco | 3 dried_tobacco | existing |
| `ergot` | mc:crafting_shapeless | mc:wheat + mc:water_bucket | ergorot_infected_wheat | changed (ids) |
| `eth_hcl` | mixing | de_ionized_water + vinegar | eth_hcl | existing |
| `fizz_grit` | mc:crafting_shapeless | psych_dust + mc:sugar | fizz_grit | new (flakka) |
| `flask` | mc:crafting_shaped | 6 mc:copper_ingot + mc:glass | flask | existing |
| `fluids/holder_with_agave_juice` | fill_receptical | mc:water_bucket + 2 agave_leaf [receptical=#drink_recepticals] | fluid agave | existing |
| `fluids/holder_with_bath_salts` | fill_receptical | mc:lava_bucket + obsidian_dust [receptical=#drug_recepticals] | fluid bath_salts | existing |
| `fluids/holder_with_belladonna_extract` | fill_receptical | mc:water_bucket + 3 belladonna_seeds [receptical=#drink_recepticals] | fluid belladonna_extract | existing |
| `fluids/holder_with_caffeine` | fill_receptical | 2 coffee_beans [receptical=#drug_recepticals] | fluid caffeine | existing |
| `fluids/holder_with_cannabis_tea` | fill_receptical | mc:water_bucket + 2 weed_leaf [receptical=#drink_recepticals] | fluid cannabis_tea | changed (ids) |
| `fluids/holder_with_coca_tea` | fill_receptical | mc:water_bucket + 2 coca_leaf [receptical=#drink_recepticals] | fluid coca_tea | changed (ids) |
| `fluids/holder_with_cocaine` | fill_receptical | mc:water_bucket + cocaine_powder [receptical=#drug_recepticals] | fluid cocaine | changed: receptical tag excludes syringe, so the recipe is no longer shadowed (bug 15.1) |
| `fluids/holder_with_coffee` | fill_receptical | mc:water_bucket + 2 coffee_beans [receptical=#suitable_hot_drink_recepticals] | fluid coffee | existing |
| `fluids/holder_with_jimsonweed_extract` | fill_receptical | mc:water_bucket + 3 jimsonweed_seeds [receptical=#drink_recepticals] | fluid jimsonweed_extract | existing |
| `fluids/holder_with_morning_glory_extract` | fill_receptical | mc:water_bucket + 3 #morning_glories [receptical=#drink_recepticals] | fluid morning_glory_extract | existing |
| `fluids/holder_with_peyote_juice` | fill_receptical | mc:water_bucket + 2 dried_peyote [receptical=#drink_recepticals] | fluid peyote_juice | existing |
| `fluids/hot_coffee` | smelting_receptical | fluid coffee | fluid coffee (warm) | restored after the empty-ingredient fix (15.5) |
| `fluids/mash_table_with_agave` | mashing | 7 agave_leaf [base_fluid=fluid mc:water] | fluid agave | existing |
| `fluids/mash_table_with_apple` | mashing | 8 #c:apples [base_fluid=fluid mc:water] | fluid apple | existing |
| `fluids/mash_table_with_banana` | mashing | 8 #c:bananas [base_fluid=fluid mc:water] | fluid banana | existing |
| `fluids/mash_table_with_corn` | mashing | 7 #c:corn [base_fluid=fluid mc:water] | fluid corn | existing |
| `fluids/mash_table_with_honey` | mashing | 8 #honey [base_fluid=fluid mc:water] | fluid honey | existing |
| `fluids/mash_table_with_juniper` | mashing | 4 juniper_berries + mc:sugar + 2 #grapes + mc:wheat [base_fluid=fluid mc:water] | fluid juniper | existing |
| `fluids/mash_table_with_pineapple` | mashing | 8 #c:pineapples [base_fluid=fluid mc:water] | fluid pineapple | existing |
| `fluids/mash_table_with_potato` | mashing | 7 mc:potato [base_fluid=fluid mc:water] | fluid potato | existing |
| `fluids/mash_table_with_red_grapes` | mashing | 8 #grapes [base_fluid=fluid mc:water] | fluid red_grapes | existing |
| `fluids/mash_table_with_rice` | mashing | 7 #c:rice [base_fluid=fluid mc:water] | fluid rice | existing |
| `fluids/mash_table_with_sugar_cane` | mashing | 7 mc:sugar_cane [base_fluid=fluid mc:water] | fluid sugar_cane | existing |
| `fluids/mash_table_with_tomato` | mashing | 7 tomato [base_fluid=fluid mc:water] | fluid tomato | existing |
| `fluids/mash_table_with_wheat` | mashing | 7 mc:wheat [base_fluid=fluid mc:water] | fluid wheat | changed: wheat input becomes tag #orangesunshine:mash_grains (wheat, rye) |
| `fluids/mash_table_with_wheat_hop` | mashing | 5 mc:wheat + 2 hop_cones [base_fluid=fluid mc:water] | fluid wheat_hop | existing |
| `fluids/pour_drink` | pour_drink | ? | ? | existing |
| `fridge` | mc:crafting_shaped | 7 mc:iron_ingot + mc:redstone + mc:snow_block | fridge | existing |
| `fridge/bark_solution_4` | fridge | bark_solution_3 | bark_solution_4 | restored |
| `fridge/dmt` | fridge | bark_solution_5 | dmt | restored |
| `fridge/opium_bottle_1` | fridge | opium_bottle_0 | opium_bottle_1 | restored (L12 fridge) |
| `fridge/opium_bottle_2` | fridge | opium_bottle_1 | opium_bottle_2 | restored (L12 fridge) |
| `fridge/opium_bottle_3` | fridge | opium_bottle_2 | opium_bottle_3 | restored (L12 fridge) |
| `glass_chalice` | mc:crafting_shaped | 4 mc:glass | glass_chalice | existing |
| `gunpowder_from_sulfur` | mc:crafting_shapeless | sulfur_powder + mc:charcoal | 2 mc:gunpowder | new (use for sulfur_powder) |
| `harmonium` | mc:crafting_shapeless | mc:glowstone_dust + dried_tobacco | harmonium | existing |
| `hash_muffin` | mc:crafting_shaped | 2 mc:cocoa_beans + dried_weed_bud + 3 mc:wheat | hash_muffin | changed (ids) |
| `jimsonweed_seeds` | mc:crafting_shapeless | jimsonweed_seed_pod | 6 jimsonweed_seeds | existing |
| `joint` | mc:crafting_shaped | 2 rolling_paper + dried_weed_bud | weed_joint | changed (ids); paper -> rolling_paper |
| `jolly_rancher` | mc:crafting_shapeless | mc:sugar + mc:sweet_berries | jolly_rancher | existing |
| `jungle_barrel` | mc:crafting_shaped | mc:iron_ingot + 3 mc:jungle_planks + 2 mc:stick | jungle_barrel | existing |
| `juniper_boat` | mc:crafting_shaped | 5 juniper_planks | juniper_boat | existing |
| `juniper_button` | mc:crafting_shapeless | juniper_planks | juniper_button | existing |
| `juniper_chest_boat` | mc:crafting_shapeless | mc:chest + juniper_boat | juniper_chest_boat | existing |
| `juniper_door` | mc:crafting_shaped | 6 juniper_planks | 3 juniper_door | existing |
| `juniper_fence` | mc:crafting_shaped | 4 juniper_planks + 2 mc:stick | 3 juniper_fence | existing |
| `juniper_fence_gate` | mc:crafting_shaped | 4 mc:stick + 2 juniper_planks | juniper_fence_gate | existing |
| `juniper_hanging_sign` | mc:crafting_shaped | 6 stripped_juniper_log + 2 mc:chain | 6 juniper_hanging_sign | new (missing on R) |
| `juniper_planks` | mc:crafting_shapeless | juniper_log | 4 juniper_planks | existing |
| `juniper_pressure_plate` | mc:crafting_shaped | 2 juniper_planks | juniper_pressure_plate | existing |
| `juniper_sign` | mc:crafting_shaped | 6 juniper_planks + mc:stick | 3 juniper_sign | existing |
| `juniper_slab` | mc:crafting_shaped | 3 juniper_planks | 6 juniper_slab | existing |
| `juniper_stairs` | mc:crafting_shaped | 6 juniper_planks | 4 juniper_stairs | existing |
| `juniper_trapdoor` | mc:crafting_shaped | 6 juniper_planks | 2 juniper_trapdoor | existing |
| `juniper_wood` | mc:crafting_shaped | 4 juniper_log | 3 juniper_wood | existing |
| `ketamine_vial` | mc:crafting_shapeless | ketamine_powder + mc:glass_bottle | ketamine_vial | existing |
| `kratom_seeds` | mc:crafting_shapeless | kratom_leaves | 2 kratom_seeds | existing |
| `lattice` | mc:crafting_shaped | 6 mc:stick + 3 #mc:planks | lattice | existing |
| `leather_from_salt` | mc:crafting_shapeless | salt_powder + mc:rotten_flesh | mc:leather | new (use for salt_powder) |
| `lsa_blotter` | shapeless_fluid | mc:paper + fluid fluid morning_glory_extract | lsa_blotter | existing |
| `lsd_blotter` | mc:crafting_shapeless | lsd_bottle + blotter | lsd_blotter | changed (ids) |
| `lsd_blotter_sheet` | mc:crafting_shapeless | blotter_sheet + lsd_bottle | lsd_blotter_sheet | new (blotter sheets, 6.1) |
| `lysergic_acid` | mc:crafting_shapeless | de_ionized_water + ergotamine + strainer | lysergic_acid | existing |
| `lysergic_acid_from_ergopeptines` | mc:crafting_shapeless | dissolved_ergopeptines_acid + strainer | lysergic_acid | new (gives the Psychedelicraft ergot branch an end) |
| `mash_tub` | mc:crafting_shaped | 5 #mc:planks + 2 mc:iron_ingot | mash_tub | existing |
| `mescaline_tea` | mc:crafting_shapeless | mescaline + mc:potion | mescaline_tea | existing |
| `mixing/angel_wash` | mixing | psych_dust + sunshine_spirit + mc:feather | angel_wash | new (PCP); third input decided (R24) |
| `mixing/bitter_ink` | mixing | psych_dust + mc:ink_sac | bitter_ink | new (25B-NBOMe) |
| `mixing/dissolved_ergopeptines_acid` | mixing | ergopeptine_crystals + de_ionized_water | dissolved_ergopeptines_acid | new (use for ergopeptine_crystals) |
| `mixing/glassmelt_base` | mixing | psych_dust + sunshine_spirit + mc:glass_pane | glassmelt_base | new (meth); third input decided (R24) |
| `mixing_table` | mc:crafting_shaped | 7 #mc:planks + mc:glass_bottle + mc:iron_ingot | mixing_table | existing |
| `morning_glory_to_seeds` | mc:crafting_shapeless | morning_glory | 6 morning_glory_seeds | existing |
| `morphine_bottle` | mc:smelting | opium_bottle_3 | morphine_bottle | existing |
| `morphine_syringe` | mc:crafting_shapeless | 3 morphine_bottle + syringe | morphine_syringe | existing |
| `mortar_pestle` | mc:crafting_shaped | 5 mc:cobblestone + mc:stick | mortar_pestle | existing |
| `mortar_pestle/ergot_powder` | mortar_pestle_recipe | ergorot_infected_wheat | ergot_powder | changed (ids) |
| `mortar_pestle/kratom_powder` | mortar_pestle_recipe | dried_kratom | kratom_powder | existing |
| `mortar_pestle/maganese_dioxide_powder` | mortar_pestle_recipe | manganese_dioxide | manganese_dioxide_powder | existing |
| `mortar_pestle/psych_dust` | mortar_pestle_recipe | psych_ore | psych_dust | new (shared) |
| `mortar_pestle/salt_powder` | mortar_pestle_recipe | salt | salt_powder | existing |
| `mortar_pestle/sulfur_powder` | mortar_pestle_recipe | sulfur | sulfur_powder | existing |
| `nbome_blotter` | mc:crafting_shapeless | bitter_ink + blotter | nbome_blotter | new (25B-NBOMe) |
| `nbome_blotter_sheet` | mc:crafting_shapeless | bitter_ink + blotter_sheet | nbome_blotter_sheet | new (25B-NBOMe, blotter sheets, 6.1) |
| `neutral_ergot_alkaloids` | mixing | ergot_alkaloids + sodium_hydroxide | neutral_ergot_alkaloids | existing |
| `oak_barrel` | mc:crafting_shaped | mc:iron_ingot + 3 mc:oak_planks + 2 mc:stick | oak_barrel | existing |
| `obsidian_bottle` | shapeless_fluid | fluid mc:lava + mc:water_bucket | obsidian_bottle | existing |
| `obsidian_dust` | shapeless_fluid | obsidian_bottle | obsidian_dust | existing |
| `obsidian_dust_to_obsidian` | mc:crafting_shaped | 9 obsidian_dust | mc:obsidian | existing |
| `opium_pipe` | mc:crafting_shapeless | opium_bottle_3 + smoking_pipe | opium_pipe | existing |
| `orange_sunshine` | mc:smelting | lsd_bottle | orangesunshine_bottle | changed (ids) |
| `orangesunshine_blotter` | mc:crafting_shapeless | orangesunshine_bottle + blotter | orangesunshine_blotter | changed (ids) |
| `orangesunshine_blotter_sheet` | mc:crafting_shapeless | blotter_sheet + orangesunshine_bottle | orangesunshine_blotter_sheet | new (blotter sheets, 6.1) |
| `paper_bag` | mc:crafting_shaped | 7 mc:paper | paper_bag | existing |
| `peyote_joint` | mc:crafting_shaped | 2 rolling_paper + dried_peyote | peyote_joint | changed: paper -> rolling_paper |
| `peyote_seeds` | mc:crafting_shapeless | peyote | 4 peyote_seeds | restored (item restored) |
| `phosphorus` | mc:smelting | mc:bone | phosphorus | existing |
| `pipe` | mc:crafting_shaped | mc:iron_ingot + 2 mc:stick + #mc:planks | smoking_pipe | existing |
| `psych_ingot` | mc:smelting | psych_ore | psych_ingot | existing |
| `purple_glass_from_manganese` | mc:crafting_shaped | 8 mc:glass + manganese_dioxide_powder | 8 mc:purple_stained_glass | new (use for manganese_dioxide_powder) |
| `rift_jar` | mc:crafting_shaped | 5 mc:glass + #mc:planks + mc:gold_ingot + mc:iron_ingot | rift_jar | existing |
| `rig` | mc:crafting_shaped | 2 mc:glass + 2 mc:glass_bottle | rig | existing |
| `rig_fill` | mc:crafting_shapeless | rig + mc:water_bucket | rig | existing |
| `rolling_paper` | mc:crafting_shapeless | 4 mc:paper | rolling_paper | existing |
| `root_bark` | mc:crafting_shapeless | #mc:logs + strainer | root_bark | existing |
| `rose_dust` | mc:crafting_shapeless | psych_dust + mc:rose_bush | rose_dust | new (2C-B) |
| `rye_seed` | mc:crafting_shapeless | rye | 2 rye_seed | new (1.12.2 assets) |
| `salvia_seeds` | mc:crafting_shapeless | salvia_leaves | 2 salvia_seeds | existing |
| `san_pedro_seeds` | mc:crafting_shapeless | san_pedro | 4 san_pedro_seeds | existing |
| `shot_glass` | mc:crafting_shaped | mc:glass | shot_glass | existing |
| `smoking_pipe` | mc:crafting_shaped | 3 #mc:logs + mc:paper | smoking_pipe | existing |
| `sodium_hydroxide` | mc:smelting | vinegar | sodium_hydroxide | existing |
| `sourin_air` | mc:crafting_shaped | nic + 2 mc:iron_ingot | sourin_air | existing |
| `spruce_barrel` | mc:crafting_shaped | mc:iron_ingot + 3 mc:spruce_planks + 2 mc:stick | spruce_barrel | existing |
| `stone_cup` | mc:crafting_shaped | 7 mc:clay_ball | stone_cup | existing |
| `strainer` | mc:crafting_shaped | 3 mc:iron_nugget | strainer | existing |
| `stripped_juniper_wood` | mc:crafting_shaped | 4 stripped_juniper_log | 3 stripped_juniper_wood | new (missing on R) |
| `sunshine_spirit_potato` | shapeless_fluid | mc:glass_bottle + fluid potato (distilled) | sunshine_spirit | new (shared) |
| `sunshine_spirit_sugar_cane` | shapeless_fluid | mc:glass_bottle + fluid sugar_cane (distilled) | sunshine_spirit | new (shared) |
| `sunshine_spirit_wheat` | shapeless_fluid | mc:glass_bottle + fluid wheat (distilled) | sunshine_spirit | new (shared) |
| `syringe` | mc:crafting_shaped | mc:iron_nugget + mc:glass + mc:iron_ingot | syringe | existing |
| `tobacco_seeds` | mc:crafting_shapeless | tobacco | 4 tobacco_seeds | existing |
| `tomato_seeds` | mc:crafting_shapeless | tomato | 6 tomato_seeds | existing |
| `tray` | mc:crafting_shaped | 3 mc:iron_ingot | tray | existing |
| `tray/crystal_meth` | tray | shard_slurry | crystal_meth | new (meth) |
| `vinegar` | mc:crafting_shapeless | mc:water_bucket + mc:sugar | vinegar | existing |
| `weed_seeds` | mc:crafting_shapeless | weed_leaf | 4 weed_seeds | restored (L16, missing on R) |
| `wet_joint` | mc:crafting_shapeless | angel_wash + weed_joint | wet_joint | new (PCP) |
| `wooden_mug` | mc:crafting_shaped | 7 #mc:planks | wooden_mug | existing |

### 9.3 Removed and dropped

| Recipe id | Reason |
|---|---|
| `bottle_to_molotov` | removed: no weapons |
| `dried_tobacco_drying_table` | dropped: duplicate of drying_table/tabacco_leaves |
| `iron_drying_table` | removed: block merged into drying_table, judgment call 3 |
| `lsd_blotter_bulk` | not restored: replaced by lsd_blotter_sheet (6.1, judgment call 24) |
| `molotov_cocktail` | removed (no weapons, spec §4) |
| `molotov_to_bottle` | removed: no weapons |
| `orangesunshine_blotter_bulk` | not restored: replaced by orangesunshine_blotter_sheet (6.1, judgment call 24) |
| `psych_axe` | removed: no tools |
| `psych_boots` | removed: no armor |
| `psych_chest` | removed: no armor |
| `psych_helmet` | removed: no armor |
| `psych_hoe` | removed: no tools |
| `psych_leggings` | removed: no armor |
| `psych_pic` | removed: no tools |
| `psych_shovel` | removed: no tools |
| `psych_sword` | removed: no weapons |

## 10. Entities, villagers and trades

| Thing | Behaviour | Status |
|---|---|---|
| `drug_dealer` profession | POI `mixing_table` (judgment call 4). Trades in 10.1. | changed |
| `drug_addict` profession | no POI; a nitwit or jobless villager fed a `hash_muffin` becomes one; buys drugs | existing |
| `shmokestackz` profession | POI `drying_table` (L16). Weed trader. Texture `entity/villager/profession/shmokestackz.png` (exists on R). L12 entity id `shmoke_stackz` aliases to a villager with this profession. | restored |
| `dr_fleur` profession | POI `compound_extractor` (L16, 1 ticket, range 1). Custom model (10.2). Sells prescriptions and the L16 list. | restored |
| `reality_rift` entity | existing; when it finishes closing it drops `rift_salt` with chance `riftSaltDropChance` (0.25) | changed |
| `molotov_cocktail` entity | removed; saved entities are discarded on load | removed |
| Hallucination entities | existing types `rasta_head`, `multiple_entity`, `single_entity`, `hostile_villagers`, `friendly_zombies`; driven by effect intensities | existing |

### 10.1 Trades

Price notation: `sell` = the villager sells (player pays emeralds), `buy` = the villager buys (player gets emeralds). Trades register on both loaders through `Services.gameplay().addVillagerTrades`. Vanilla offers two random entries per level.

| Villager | Level | Trades | Status |
|---|---|---|---|
| `drug_dealer` | 1 | existing R level 1 list (weed_leaf, weed_seeds, hash_muffin, coca_leaf, coca_seeds, peyote, cigarette) | existing (ids) |
| `drug_dealer` | 2 | existing R level 2 list; plus sell `filled_bowl` of kava (2 emeralds) | changed |
| `drug_dealer` | 3 | existing R level 3 list (harmonium dyed-armor trade only if `enableHarmonium`) | existing |
| `drug_dealer` | 4 | sell how-to books: Weed, Shrooms, Cocaine, Mescaline, Opium, DMT, LSD (3 emeralds + book each); sell counterfeit `perc_30` (2 emeralds) | new |
| `drug_dealer` | 5 | sell how-to books: Ketamine, Meth, PCP, Fentanyl, 25B-NBOMe, Flakka, 2C-B, MDMA (5 emeralds + book each) | new |
| `drug_addict` | 1 | existing R buy list | existing (ids) |
| `farmer` | 1 | existing R list if `farmerDrugDeals` | existing |
| `shmokestackz` | 1 | buy weed_bud, weed_leaf (1 item for 1 emerald) | restored (L16) |
| `shmokestackz` | 2 | buy dried_weed_bud, dried_weed_leaf, weed_seeds | restored (L16) |
| `shmokestackz` | 3 | sell weed_seeds, weed_joint (1 emerald for 1 item) | restored (L16) |
| `shmokestackz` | 4 | sell dried_weed_bud, weed_extract | restored (L16) |
| `shmokestackz` | 5 | sell weed_extract, weed_joint | restored (L16) |
| `dr_fleur` | 1 | buy red_shrooms, brown_shrooms, opium_bottle_0 (1 item for 1 emerald) | restored (L16) |
| `dr_fleur` | 2 | buy dried_red_shrooms, dried_brown_shrooms; sell valium (2 emeralds) | restored + new |
| `dr_fleur` | 3 | sell lsd_blotter, orangesunshine_blotter (1 emerald); sell xanax, oxycodone (3 emeralds) | restored + new |
| `dr_fleur` | 4 | sell dmt, dmt_5_meo (1 emerald); sell genuine perc_30 (4 emeralds), steroids (4 emeralds) | restored + new |
| `dr_fleur` | 5 | sell lsd_bottle, orangesunshine_bottle (1 emerald, L16 price) | restored (L16) |

L16 trades used `maxUses` 10 and 20 villager XP for every entry. Restored entries keep that.

### 10.2 Dr. Fleur look (owner references, `references/dr_fleur/README.md`)

- Sunflower head: dark seed disc, two layered petal rings that extend past the head box, one large human eye (white sclera, brown iris).
- The eye follows the nearest player through the head look and blinks every few seconds.
- White lab coat, light blue shirt and tie, stethoscope.
- Separate posed arms: right hand thumbs up, left hand holds a blue clipboard.
- Custom villager model, not a profession overlay. Plan 3 ships a first model. Plan 5 refines the art. The owner reference images are local only and are never shipped.

## 11. Worldgen

| Feature | Placement | Biomes | Status |
|---|---|---|---|
| juniper_tree_checked | count 1 (x19) or 3 (x1) | tag `has_feature/juniper_tree`: windswept hills, windswept forest, windswept gravelly hills, meadow, savanna plateau (tag was empty) | changed (bug 15.3) |
| cannabis, hop, tobacco, coffea, coca, salvia, kratom tilled patches | rarity 1/160 | tag `has_feature/tilled_patch` | changed (bug 15.4: never spawn) |
| psych_ore | ore vein 8, count 8, y 25 to 50 (L16) | all overworld | restored |
| ayahuasca vine patch | random patch | jungle (L16) | restored |
| red_shrooms, brown_shrooms patches | random patch | every non-jungle overworld biome, low light (L16) | restored |
| peyote and san_pedro patches | random patch | desert and beach (L16); R peyote tag kept | restored |
| mushroom_cubensis patch | rarity 1/24 | swamp, mangrove swamp, dark forest | new |
| kava_plant patch | random patch | jungle, sparse jungle, bamboo jungle (R24) | new |
| sulfur_ore, salt_deposit, pyrolusite, phosphorus_ore | as R | overworld | existing (loot fixed) |
| morning_glory, belladonna, jimsonweed, tomato, agave patches | as R | as R | existing |

Chest loot: the R tables under `orangesunshine:chests/*` are never added to vanilla chests today (bug 15.8). Plan 3 injects them, plus `orangesunshine:chests/pharmacy` (prescriptions) into village temple chests (weight high), dungeons and mineshafts (weight low). How-to books go into the same injected pools.

Each feature keeps its `PSConfig.balancing.worldGeneration` toggle. New toggles: `psychOre`, `ayahuasca`, `shrooms`, `sanPedro`, `mushroomCubensis`, `kava`.

## 12. How-to books

Vanilla written books with author `Orange Sunshine`, generation `original`. Pages list steps as "inputs + machine -> output" only (content rule, section 1). No counts, no temperatures, no conditions. The page text comes from lang keys, so translations are possible.

| Title | Covers | Sold by | Loot |
|---|---|---|---|
| How to Weed | cannabis, weed extract, hash muffin, cake bar | dealer 4 | village, dungeon |
| How to Shrooms | psilocybin, cubensis | dealer 4 | village, dungeon |
| How to Cocaine | cocaine chain, coke cake | dealer 4 | dungeon, mineshaft |
| How to Mescaline | peyote, San Pedro, mescaline tea | dealer 4 | village (desert) |
| How to Opium | opium bottles, morphine, codeine, heroin | dealer 4 | dungeon, mineshaft |
| How to DMT | DMT, 5-MeO-DMT, ayahuasca (1.16.5 how-to-dmt.txt model) | dealer 4 | dungeon |
| How to LSD | LSD, ALD-52, blotters and blotter sheets (1.16.5 how-to-lsd.txt model) | dealer 4 | dungeon, mineshaft |
| How to Ketamine | ketamine | dealer 5 | mineshaft |
| How to Meth | crystal meth | dealer 5 | mineshaft |
| How to PCP | angel wash, wet joint, angel dust | dealer 5 | dungeon |
| How to Fentanyl | void paste, fentanyl powder, pill binder | dealer 5 | mineshaft |
| How to 25B-NBOMe | bitter ink, 25B blotter, 25B blotter sheet | dealer 5 | dungeon |
| How to Flakka | fizz grit, flakka gravel | dealer 5 | mineshaft |
| How to 2C-B | rose dust, 2C-B pills | dealer 5 | dungeon |
| How to MDMA | MDMA, MDA, PMA | dealer 5 | dungeon |

Example page (How to DMT, page 2): `Logs + Strainer -> Root Bark (crafting)`, `Root Bark + De-ionized Water + Vinegar -> Bark Solution (crafting)`, `Bark Solution -> stage 2 (furnace)`. Step text never says how much, how hot or how long.

## 13. Commands, game rules and config

| Thing | Behaviour | Status |
|---|---|---|
| `/drug <targets> dose <substance> <tier>` | applies one dose of that tier | new |
| `/drug <targets> get [substance]` | prints units, tier, phase, tolerance | changed |
| `/drug <targets> clear [substance]` | clears doses (not tolerance) | changed |
| `/drug <targets> tolerance <substance> <-0.3..0.9>` | sets tolerance | new |
| `/drug <targets> lock`, `set`, `add` | kept for the game-only states; `set` on a substance maps to the nearest tier | changed |
| `/hallucinate`, `/vomit` | existing | existing |
| game rule `orangesunshine:do_sleep_deprivation` | existing | existing |
| `PSConfig.balancing.substances` | `timeScale` 1.0, `minActiveTicks` 1200, `interactionDamage` true, `lethalInteractions` true, `overdose` true, `counterfeitLaceChance` 0.3, `ergotDropChance` 0.05, `riftSaltDropChance` 0.25, `smokersCough` true, `breakthroughs` true | new |
| `PSConfig.balancing.seizure` | `chancePerSecond` 0.04, `cooldownTicks` 2400, `collapseTicks` 100 (added in Plan 3 pre-flight, Claude's call, owner may change) | new |
| `PSConfig.balancing` | remove `ironDryingTableTickDuration`, `disableMolotovs`; add worldgen toggles from section 11 | changed |

`breakthroughs` false: the six breakthrough substances behave like every other substance at heavy, and the world stays visible (P4-R6). The server sends the value with the substance definitions when a player joins and to every player after `/reload`. The server reads `orangesunshine.json` once, at the first config access, and `/reload` does not read it again, so an edit to the file takes effect after a server restart.

All commands need permission level 2. Substance arguments suggest ids and accept aliases.

## 14. Canonical ids and aliases

Aliases keep old worlds loading (spec section 5). The alias mechanism is the builder's call (spec section 18). Plan 3 uses NeoForge `Registry#addAlias` and, on Fabric, a common `MappedRegistry` alias mixin behind `RegistryHelper.addAlias`.

| Registry | Old id | Canonical id | Source |
|---|---|---|---|
| item | `cannabis_buds` | `weed_bud` | R |
| item | `cannabis_leaf` | `weed_leaf` | R |
| item | `cannabis_seeds` | `weed_seeds` | R |
| item | `dried_cannabis_buds` | `dried_weed_bud` | R |
| item | `dried_cannabis_leaf` | `dried_weed_leaf` | R |
| item | `joint` | `weed_joint` | R |
| item | `coca_leaves` | `coca_leaf` | R |
| item | `lsd25` | `lsd_bottle` | R |
| item | `ald52` | `orangesunshine_bottle` | R |
| item | `ergot` | `ergorot_infected_wheat` | R |
| item | `red_magic_mushrooms` | `red_shrooms` | R |
| item | `brown_magic_mushrooms` | `brown_shrooms` | R |
| block | `cannabis` | `weed` | R |
| block | `tobacco` | `tobacco_plant` | R |
| block | `peyote` | `peyote_plant` | R |
| block | `ayahuasca_block` | `ayahuasca` | R |
| item | `cannabis` (none) | - | R had no item `cannabis` |
| item | `psych_axe` | `psych_ingot` | removed content |
| item | `psych_boots` | `psych_ingot` | removed content |
| item | `psych_chest` | `psych_ingot` | removed content |
| item | `psych_helmet` | `psych_ingot` | removed content |
| item | `psych_hoe` | `psych_ingot` | removed content |
| item | `psych_leggings` | `psych_ingot` | removed content |
| item | `psych_pic` | `psych_ingot` | removed content |
| item | `psych_shovel` | `psych_ingot` | removed content |
| item | `psych_sword` | `psych_ingot` | removed content |
| item | `molotov_cocktail` | `bottle` | removed content |
| item | `iron_drying_table` | `drying_table` | removed content |
| block | `iron_drying_table` | `drying_table` | merged machine |
| block | `weed_crop` | `weed` | L12 |
| block | `coca_crop` | `coca` | L12 |
| block | `tobacco_crop` | `tobacco_plant` | L12 |
| block | `peyote_crop` | `peyote_plant` | L12 |
| block | `san_pedro_crop` | `san_pedro_plant` | L12 |
| block | `ayahuasca_crop` | `ayahuasca` | L12 |
| block | `red_mushroom_crop` | `red_shrooms` | L12 |
| block | `brown_mushroom_crop` | `brown_shrooms` | L12 |
| item | `weed` | `weed_bud` | L12 (spec section 9; check the 1.12.2 registry before adding) |
| item | `weed_seed` | `weed_seeds` | L12 (spec section 9; check the 1.12.2 registry before adding) |
| item | `lsd` | `lsd_bottle` | L12 (spec section 9; check the 1.12.2 registry before adding) |
| item | `orangesunshine` | `orangesunshine_bottle` | L12 (spec section 9; check the 1.12.2 registry before adding) |
| item | `psych_legs` | `psych_ingot` | L12 (spec section 9; check the 1.12.2 registry before adding) |
| entity | `molotov_cocktail` | removed (discard) | removed content |
| entity | `shmoke_stackz` | `minecraft:villager` + `shmokestackz` profession | L12 |
| villager profession | `orangesunshine:shmoke_stackz` | `orangesunshine:shmokestackz` | L12 |
| effect | `visual/visual_snow` | `visual/geometry` | geometry level 1 is visual snow (P4-R19). All effect aliases are in `docs/effect-library.md` |
| substance (codec) | `coccaine` | `cocaine` | R or L16 drug id |
| substance (codec) | `tobacco` | `nicotine` | R or L16 drug id |
| substance (codec) | `weed` | `cannabis` | R or L16 drug id |
| substance (codec) | `red_shrooms` | `psilocybin` | R or L16 drug id |
| substance (codec) | `brown_shrooms` | `psilocybin` | R or L16 drug id |
| substance (codec) | `peyote` | `mescaline` | R or L16 drug id |
| substance (codec) | `lsd_bottle` | `lsd` | R or L16 drug id |
| substance (codec) | `lsd_blotter` | `lsd` | R or L16 drug id |
| substance (codec) | `orangesunshine_bottle` | `ald52` | R or L16 drug id |
| substance (codec) | `orangesunshine_blotter` | `ald52` | R or L16 drug id |
| substance (codec) | `dmt_5_meo` | `5_meo_dmt` | R or L16 drug id |
| substance (codec) | `nic` | `nicotine` | R or L16 drug id |
| substance (codec) | `mdma (PartyEffect)` | `mdma` | R or L16 drug id |

R-only ids with no 1.16.5 counterpart keep their ids (for example `potted_cannabis`, `dried_coca_leaves`).

Blotter sheets (6.1) change no existing id. `blotter`, `lsd_blotter` and `orangesunshine_blotter` keep their meaning as single tabs. The planned id `25b_blotter` was never released and becomes `nbome_blotter` with no alias.

## 15. Known bugs to fix

| # | Bug | Fix and test |
|---|---|---|
| 15.1 | `fluids/holder_with_cocaine` shadows `cocaine_syringe` | Both recipes take syringe + water bucket + cocaine powder. The recipe manager returns `cocaine_syringe`, so the fill recipe never runs. Keep `cocaine_syringe` (L16 item, now a real dose). Exclude `syringe` from the fill recipe's receptical tag so its own grid is distinct. GameTest `cocaineFillRecipeReachable`; remove the entry from `SHADOWED_CRAFTING_RECIPES`. |
| 15.2 | `san_pedro_plant` loot has unreachable entries | Pools check age 3, 1, 2 and 3 again, then an unconditional pool. The block extends `CactusBlock` (age 0 to 15). Rewrite: drop `san_pedro` on every break, `san_pedro_seeds` at age 15, cutting with shears. GameTest `sanPedroLootHasNoDuplicatePools`. |
| 15.3 | Juniper trees never generate | `has_feature/juniper_tree` is empty. Fill it (section 11). GameTest `juniperTreeBiomeTagNotEmpty`. |
| 15.4 | Untilled patches never spawn | `TilledPatchFeature` sets `NATURAL` on the crop state, and `canSurvive` on grass needs that property. Find which crop lacks `NATURAL` or fails the survival check, fix it, and place one patch in a GameTest (`tilledPatchPlacesCrops`, per crop). |
| 15.5 | Empty-ingredient crash path | `SmeltingFluidRecipe` and `FluidAwareShapelessRecipe` use `Ingredient.of(Stream.of())` as a sentinel. Replace it with `Optional<Ingredient>` and fluid-only matching. Restores `hot_coffee`. GameTest `fluidOnlyRecipeLoadsAndMatches`. |
| 15.6 | Mixing table ignores all but the first ingredient | `MixingTableRecipe.matches` tests only ingredient 0 against one input slot, so de-ionized water alone makes eth_hcl. Use 3 input slots and an unordered full match. GameTest `mixingNeedsAllIngredients`. |
| 15.7 | Fill recipe replaces a different fluid | `FillRecepticalRecipe` matches a container that already holds another fluid and overwrites it. Match only empty containers or the same fluid. GameTest `fillDoesNotReplaceOtherFluid`. |
| 15.8 | Chest loot is never injected | `orangesunshine:chests/*` tables exist, but no code adds them to vanilla chests (`LootTableAccessor` has no caller). Add a loot injection helper on both loaders. GameTest `templeChestContainsModPool`. |
| 15.9 | 8 blocks have no loot table | `agave_plant`, `ayahuasca_block`, `belladonna`, `coke_cake`, `cut_poppy`, `jimsonweed`, `juniper_wall_hanging_sign`, `tomatoes` (test constant `BLOCKS_WITHOUT_LOOT_TABLE`). Also the 4 ores and `potted_morning_glory`. Add tables, restore the parked ones, and empty the constant. |
| 15.10 | `required: false` in the shrooms tag | `tags/item/drugs/shrooms.json` marks `red_shrooms` and `brown_shrooms` optional because the items were missing. Restore the items and remove the flag. GameTest `shroomsTagResolvesBothItems`. |
| 15.11 | Ayahuasca not drinkable (issue #2) | Make `ayahuasca` a drink item (4.2). |
| 15.12 | `nic` and `weed_extract` have no use (issue #1) | 4.2. |
| 15.13 | Pipe, bong and rig give no hint | Tooltip and action-bar hint (4.2). |
| 15.14 | `cocaine_syringe` and `morphine_syringe` apply no drug on R | `InjectableItem` has no influence. Apply the intravenous dose (4.2). |
| 15.15 | Sulfur, salt and manganese dioxide are unobtainable | The ore loot tables are parked. Restore them (15.9). |

## 16. Open questions for the owner

Only questions whose answer changes what gets built.

1. **Meth and PCP inputs.** Ruled (R24): glass pane for meth, feather for PCP. Closed.
2. **Kava source.** Ruled (R24): kava stays, with the dealer trade and a wild kava plant in jungle biomes. Closed.
3. **Psychedelic overdose.** Ruled (R24): classic psychedelics have no damage overdose, only bad-trip and intensity effects. Closed.
4. **Seizure depiction.** Resolved (owner, 2026-12-03): seizures are implemented as a no-flash collapse event (judgment call 25). Closed.
5. **Bong and rig water.** Resolved (owner, 2026-12-03): "filled when water is added like how a water bottle works and water runs out after x uses". The bong and the rig are filled by using them on a water source (like a glass bottle) or with the existing `bong_fill` / `rig_fill` recipes. Each use (rip or dab) uses one charge; after `bong_water_uses` charges the item is empty again and cannot be used until refilled. The item model shows the filled sprite while it holds water and the empty sprite otherwise (approved batch-1 sprites `filled_bong`, `filled_rig`). `bong_water_uses` is a config value, default 8 (Claude's call; owner can change it). Closed.
