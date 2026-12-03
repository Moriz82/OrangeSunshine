# Reconcile of Plan 3 and Plan 4 (2026-12-03)

`docs/effect-library.md` is the authority for effect ids. The feature spec and Plan 3 follow it.

## 1. Effect ids respelled to the library (19 ids, 150 occurrences)

| Was | Now | Reason |
|---|---|---|
| `auditory/distortion`, `enhancement`, `hallucinations`, `suppression` | `auditory/auditory_distortion`, `auditory_enhancement`, `auditory_hallucinations`, `auditory_suppression` | The library keeps the full wiki name. |
| `auditory/tinnitus` | `auditory/ringing_in_ears` | Library row, an alias of `auditory/auditory_distortion`. |
| `visual/drifting`, `haze`, `disconnection`, `acuity_enhancement`, `acuity_suppression` | `visual/visual_drifting`, `visual_haze`, `visual_disconnection`, `visual_acuity_enhancement`, `visual_acuity_suppression` | Same rule. Plan 3's JSON example also used `visual/drifting`. |
| `visual/synaesthesia` | `cognitive/synaesthesia` | The library puts it in the cognitive group. |
| `cognitive/perception_of_eternalism`, `perception_of_interdependent_opposites`, `perception_of_self_design` | `cognitive/feelings_of_eternalism`, `feelings_of_interdependent_opposites`, `feelings_of_self_design` | Section 12 spelling. |
| `cognitive/temporal_spatial_cognitive_distortion` | `cognitive/visual_temporal_spatial_cognitive_distortion` | Section 12 spelling. |
| `cognitive/delirium_tremens`, `cognitive/sleep_paralysis` | `physical/delirium_tremens`, `physical/sleep_paralysis` | The library puts them in the physical group. |
| `physical/restless_leg_syndrome` | `physical/restless_legs` | Section 12 spelling. |
| `cognitive/perception_of_predeterminism` | `cognitive/feelings_of_predeterminism` | Missing from the library, see section 2. |

## 2. Rows added to the library ("added in reconcile", 4)

| Id | Kind | Why |
|---|---|---|
| `physical/strength_enhancement` | new module, SRV, `ATTACK_DAMAGE` +30% * i | Steroids need it. It was a game-only id with no module. |
| `physical/muscle_tremors` | alias of `physical/motor_control_loss` | Used by substances. The module already has a hand tremble. |
| `physical/rapid_breathing` | omission index, class B | Used by substances. No game analogue. |
| `cognitive/feelings_of_predeterminism` | omission index, class A | Used by substances. No honest game channel. |

## 3. Feature spec 4.9 and 4.10 aligned to the library

- 91 of 224 catalog rows changed kind. Module to omitted: 32. Closest to omitted: 30. Module to closest: 23. Closest to module: 5. Omitted to closest: 1.
- Game form text now comes from the library for every row whose kind changed. Alias rows name their target module.
- 4.9 per-substance lists are regrouped by the library: omitted ids moved to the `omitted:` line, and the `†` mark now means "library alias".
- `cognitive/compulsive_redosing` stays omitted as a module. Plan 3 owns the craving mechanic (Plan 3 Task 6).

## 4. Contract changes (Plan 3 now implements Plan 4)

| Item | Change |
|---|---|
| `EffectFrame` | Defined twice (Plan 3 Task 4 and Plan 4 Task 2, same package). Plan 3 definition removed. |
| `EffectIntensities` | Plan 3 had a class in `substance.effect`. Plan 3 now uses Plan 4's interface in `moriz.orangesunshine.effect`. |
| Sources | Plan 3 Task 4 adds `SubstanceServerSource implements ServerEffectSource` and `SubstanceClientSource implements ClientEffectSource`. It installs them with `EffectSources.setServer` and `ClientEffectSources.set`. |
| Combining | Plan 3's "maximum wins" is replaced by `EffectSink.add` (probabilistic OR), as the library says. |
| Index | `SubstanceIndex.effectIds` and `effectIndex` are replaced by `effectKeys(int)` resolved with `Effects.resolve`. |
| Tint and geometry | `Substance` gains `tintRgb` and `geometryStyle`, written with `setTintRgb` and `setGeometryStyle`. |
| Order | Plan 4 Tasks 1 to 3 land before Plan 3 Task 2. Plan 4's legacy sources are only defaults. |
| Plan 4 Task 3 and 20 | Legacy sources start as defaults and are deleted in Task 20 once Plan 3's sources are installed. |

## 5. Overlap resolved

| Item | Ruling |
|---|---|
| Legacy bridge (Plan 3 `LegacyDrugBridge`, Plan 4 `LegacyEffectMapping`) | Plan 3 keeps only the substance to `DrugType` bridge for the old shaders. Plan 4 Task 20 deletes both. |
| Nausea and vomiting (Plan 3 Task 6, Plan 4 Task 16) | Plan 3 writes `physical/nausea` and `cognitive/anxiety` intensities. Plan 4 owns the vomit trigger. Plan 3 keeps Slowness and damage. |
| `Stomach.java`, `DrugProperties.java` (both plans edit them) | Sequenced: Plan 3 changes land first, in separate methods. |
| Physical modules (speed, dig speed, hunger, strength) | Plan 4 Task 16, as the library says. |
| Craving (`compulsive_redosing`) | Plan 3 Task 6. No module. |

## 6. Rulings applied

| Ruling | Where |
|---|---|
| R21 | Spec sections 6 and 11.2, Plan 4 constraints and rulings. |
| R22 | Spec 11.4 and the performance check, Plan 4 Tasks 18 and 19. |
| R23 | Spec 11.2, Plan 4 Task 9 (hint, unbound key, tests). |
| R24 | Meth and PCP third input, wild kava (`kava_plant`, `kava_root`, jungle patch, FS 4.2, 6, 7, 11, Plan 3 Tasks 2, 5, 10, 13), classic psychedelics without overdose damage (FS 23, 4.6, Plan 3 Task 6). FS 16 questions 1 to 3 closed. |
| Seizure | Pending owner; provisional default: no-flash collapse event (screen shake + dim + brief loss of control), no flashing. Marked in FS (judgment call 25, 4.6, 4.10, question 16.4), the library, Plan 3 and Plan 4. Nothing is built. |

## 7. Not resolved

- Seizure depiction waits for the owner.
- Plan 4 thresholds (2.0 ms GPU, 3.0 ms frame delta) are still proposals. Mac OpenGL may lack timer queries.
- FS counts are now 221 items and 76 blocks. Plan 3 Task 17 checks the recipe count of 214, which is unchanged.
