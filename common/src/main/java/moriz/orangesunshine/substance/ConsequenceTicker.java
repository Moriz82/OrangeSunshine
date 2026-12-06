package moriz.orangesunshine.substance;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSDamageTypes;
import moriz.orangesunshine.PSSounds;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.ConsequenceState.Channel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * The server consequences of the doses a player carries, once per engine tick
 * ({@link DoseEngine#tickPlayer}). It writes the player's {@link ConsequenceState}, which the effect
 * sources hand to the {@code EffectSink}.
 *
 * <ul>
 *   <li><b>Interactions (FS 4.5).</b> Caution (both at light or higher): nausea and anxiety at
 *       0.25. Unsafe (both at common or higher): nausea at 0.5, Slowness I, a vomit request once per
 *       minute ({@code Stomach.substanceVomit}, never counted toward the over-eating death), and 1 damage every 10 s of the pair's damage type when either side is strong or
 *       higher. Dangerous (both at light or higher): a blackout chance every 30 s and 1 damage every
 *       5 s, 2 when either side is strong. Interaction damage leaves the player at half a heart,
 *       unless {@code lethalInteractions} is on, a side is strong and the summed units reach heavy.</li>
 *   <li><b>Overdose (FS 4.6).</b> A substance at or above its overdose line deals its damage type
 *       every 5 s. An opioid over its line holds {@code physical/respiratory_depression} at 1.0.
 *       Sleeping with a depressant at the heavy tier deals {@code in_sleep}. Classic psychedelics
 *       have no overdose entry (R24), so they never deal overdose damage.</li>
 *   <li><b>Craving (FS 4.10).</b> A substance that lists {@code cognitive/compulsive_redosing} shows
 *       a hint and the craving HUD flag when a dose wears off.</li>
 *   <li><b>Smoker's cough (judgment call 20).</b> Heavy smoking of nicotine and cannabis over the
 *       last three Minecraft days adds a cough sound and a short Slowness I. No permanent harm.</li>
 * </ul>
 *
 * Strong-tier vomiting (FS 4.6 alcohol, FS 4.10 nausea) comes from each substance's own
 * {@code physical/nausea} entry through the Plan 4 vomit trigger, not from here.
 */
public final class ConsequenceTicker {
    /** FS 4.5 Dangerous: damage every 5 s. */
    public static final int DANGEROUS_DAMAGE_INTERVAL = 100;
    /** FS 4.5 Unsafe: damage every 10 s. */
    public static final int UNSAFE_DAMAGE_INTERVAL = 200;
    /** FS 4.5 Unsafe: one vomit request per minute. */
    public static final int UNSAFE_VOMIT_INTERVAL = 1200;
    /** FS 4.5 Dangerous: one blackout roll every 30 s, a blackout lasts 3 s. */
    public static final int BLACKOUT_INTERVAL = 600;
    public static final int BLACKOUT_TICKS = 60;
    /** FS 4.5 gives no blackout chance. Claude's call; the owner may change it. */
    public static final float BLACKOUT_CHANCE = 0.25f;
    /** FS 4.6: overdose damage every 5 s. */
    public static final int OVERDOSE_DAMAGE_INTERVAL = 100;
    /** FS 4.6 gives no overdose damage amount. Claude's call: one heart, like the strong Dangerous pair. */
    public static final float OVERDOSE_DAMAGE = 2f;
    /** FS 4.7 naloxone withdrawal: nausea and anxiety at 0.6 for 600 ticks. */
    public static final int WITHDRAWAL_TICKS = 600;
    public static final float WITHDRAWAL_LEVEL = 0.6f;
    /** FS 4.10: the craving hint and how long its HUD icon shows (Claude's call: one minute). */
    public static final String CRAVING_MESSAGE = "message.orangesunshine.craving";
    public static final int CRAVING_TICKS = 1200;
    /**
     * Judgment call 20: the smoked units over the last three days that count as heavy smoking
     * (three heavy doses' worth), the cough chance per tick (about once a minute) and the Slowness
     * ticks of one cough. The FS gives no numbers. Claude's call; the owner may change them.
     */
    public static final float SMOKERS_COUGH_UNITS = 30f;
    public static final float COUGH_CHANCE = 1f / 1200f;
    public static final int COUGH_SLOWNESS_TICKS = 40;

    private static final float CAUTION_LEVEL = 0.25f;
    private static final float UNSAFE_NAUSEA = 0.5f;
    /** The Unsafe Slowness I is refreshed to this many ticks when it runs low. */
    private static final int UNSAFE_SLOWNESS_TICKS = 40;
    private static final Identifier COMPULSIVE_REDOSING = OrangeSunshine.id("cognitive/compulsive_redosing");
    private static final RiskLevel[] LEVELS = RiskLevel.values();

    /** Pair risks of the last index, {@code -1} for none, else the {@link RiskLevel} ordinal. Server thread only. */
    private static SubstanceIndex riskIndex;
    private static byte[][] riskMatrix;

    private ConsequenceTicker() {
    }

    public static void tick(ServerPlayer player, SubstanceState state, SubstanceIndex index, SubstanceConfig cfg) {
        DrugProperties properties = DrugProperties.of(player);
        ConsequenceState consequences = properties.getConsequences();
        boolean changed = interactions(player, properties, consequences, state, index, cfg);
        changed |= overdose(player, properties, consequences, state, index, cfg);
        changed |= cravings(player, consequences, state, index);
        smokersCough(player, consequences, cfg);
        if (changed) {
            properties.markDirty();
        }
    }

    /** True when the player smoked enough over the last three days to cough (judgment call 20). */
    public static boolean coughs(ConsequenceState consequences, long gameTime, SubstanceConfig cfg) {
        return cfg.smokersCough && consequences.smokedUnits(gameTime) >= SMOKERS_COUGH_UNITS;
    }

    /** FS 4.7 naloxone: every opioid goes to 0 units and the withdrawal starts. Tolerance stays. */
    public static void naloxone(ServerPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        SubstanceState state = properties.getSubstances();
        SubstanceIndex index = SubstanceManager.current();
        boolean cleared = false;
        for (int s = 0; s < index.size(); s++) {
            if (index.get(s).groups().contains("opioid")) {
                cleared |= state.clearDose(s);
            }
        }
        if (cleared) {
            ConsequenceState consequences = properties.getConsequences();
            consequences.start(Channel.WITHDRAWAL_NAUSEA, WITHDRAWAL_LEVEL, WITHDRAWAL_TICKS);
            consequences.start(Channel.WITHDRAWAL_ANXIETY, WITHDRAWAL_LEVEL, WITHDRAWAL_TICKS);
            properties.markDirty();
        }
    }

    private static boolean interactions(ServerPlayer player, DrugProperties properties, ConsequenceState consequences,
            SubstanceState state, SubstanceIndex index, SubstanceConfig cfg) {
        float nausea = 0f;
        float anxiety = 0f;
        boolean unsafe = false;
        ResourceKey<DamageType> unsafeDamage = null;
        boolean dangerous = false;
        ResourceKey<DamageType> dangerousDamage = null;
        float dangerousAmount = 0f;
        boolean lethal = false;
        byte[][] risks = risks(index);
        for (int a = 0; a < index.size(); a++) {
            Optional<PotencyTier> tierA = state.consequenceTier(a);
            if (tierA.isEmpty()) {
                continue;
            }
            for (int b = a + 1; b < index.size(); b++) {
                int risk = risks[a][b];
                if (risk < 0) {
                    continue;
                }
                Optional<PotencyTier> tierB = state.consequenceTier(b);
                if (tierB.isEmpty()) {
                    continue;
                }
                PotencyTier low = tierA.get().compareTo(tierB.get()) <= 0 ? tierA.get() : tierB.get();
                PotencyTier high = low == tierA.get() ? tierB.get() : tierA.get();
                boolean strong = high.compareTo(PotencyTier.STRONG) >= 0;
                switch (LEVELS[risk]) {
                    case CAUTION -> {
                        if (low.compareTo(PotencyTier.LIGHT) >= 0) {
                            nausea = Math.max(nausea, CAUTION_LEVEL);
                            anxiety = Math.max(anxiety, CAUTION_LEVEL);
                        }
                    }
                    case UNSAFE -> {
                        if (low.compareTo(PotencyTier.COMMON) >= 0) {
                            nausea = Math.max(nausea, UNSAFE_NAUSEA);
                            unsafe = true;
                            if (strong && unsafeDamage == null) {
                                unsafeDamage = damageType(index.get(a), index.get(b));
                            }
                        }
                    }
                    case DANGEROUS -> {
                        if (low.compareTo(PotencyTier.LIGHT) >= 0) {
                            dangerous = true;
                            float amount = strong ? 2f : 1f;
                            if (amount > dangerousAmount) {
                                dangerousAmount = amount;
                                dangerousDamage = damageType(index.get(a), index.get(b));
                            }
                            lethal |= cfg.lethalInteractions && strong
                                    && state.effectiveUnits(a) + state.effectiveUnits(b) >= PotencyTier.HEAVY.units();
                        }
                    }
                }
            }
        }
        boolean changed = consequences.hold(Channel.INTERACTION_NAUSEA, nausea);
        changed |= consequences.hold(Channel.INTERACTION_ANXIETY, anxiety);

        if (unsafe) {
            MobEffectInstance slowness = player.getEffect(MobEffects.SLOWNESS);
            if (slowness == null || slowness.getDuration() < UNSAFE_SLOWNESS_TICKS / 2) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, UNSAFE_SLOWNESS_TICKS, 0));
            }
            if (++consequences.unsafeVomitTicks >= UNSAFE_VOMIT_INTERVAL) {
                consequences.unsafeVomitTicks = 0;
                properties.getStomach().substanceVomit();
            }
        } else {
            consequences.unsafeVomitTicks = 0;
        }
        if (cfg.interactionDamage && unsafeDamage != null) {
            if (++consequences.unsafeDamageTicks >= UNSAFE_DAMAGE_INTERVAL) {
                consequences.unsafeDamageTicks = 0;
                hurt(player, properties, unsafeDamage, 1f, false);
            }
        } else {
            consequences.unsafeDamageTicks = 0;
        }

        if (dangerous) {
            if (++consequences.blackoutTicks >= BLACKOUT_INTERVAL) {
                consequences.blackoutTicks = 0;
                if (player.getRandom().nextFloat() < BLACKOUT_CHANCE) {
                    consequences.start(Channel.BLACKOUT, 1f, BLACKOUT_TICKS);
                    changed = true;
                }
            }
        } else {
            consequences.blackoutTicks = 0;
        }
        if (cfg.interactionDamage && dangerous) {
            if (++consequences.dangerousDamageTicks >= DANGEROUS_DAMAGE_INTERVAL) {
                consequences.dangerousDamageTicks = 0;
                hurt(player, properties, dangerousDamage, dangerousAmount, lethal);
            }
        } else {
            consequences.dangerousDamageTicks = 0;
        }
        return changed;
    }

    private static boolean overdose(ServerPlayer player, DrugProperties properties, ConsequenceState consequences,
            SubstanceState state, SubstanceIndex index, SubstanceConfig cfg) {
        ResourceKey<DamageType> damage = null;
        float worst = 0f;
        boolean respiratory = false;
        boolean heavyDepressant = false;
        if (cfg.overdose) {
            for (int s = 0; s < index.size(); s++) {
                Optional<PotencyTier> tier = state.consequenceTier(s);
                if (tier.isEmpty()) {
                    continue;
                }
                Substance substance = index.get(s);
                heavyDepressant |= tier.get() == PotencyTier.HEAVY && substance.groups().contains("depressant");
                if (substance.overdose().isEmpty()) {
                    continue;
                }
                OverdoseSpec spec = substance.overdose().get();
                float ratio = state.effectiveUnits(s) / spec.lineUnits();
                if (ratio >= 1f) {
                    if (ratio > worst) {
                        worst = ratio;
                        damage = spec.damage();
                    }
                    respiratory |= substance.groups().contains("opioid");
                }
            }
        }
        boolean changed = consequences.hold(Channel.RESPIRATORY, respiratory ? 1f : 0f);
        if (damage != null) {
            if (++consequences.overdoseDamageTicks >= OVERDOSE_DAMAGE_INTERVAL) {
                consequences.overdoseDamageTicks = 0;
                hurt(player, properties, damage, OVERDOSE_DAMAGE, true);
            }
        } else {
            consequences.overdoseDamageTicks = 0;
        }
        if (heavyDepressant && player.isSleeping()) {
            if (++consequences.sleepDamageTicks >= OVERDOSE_DAMAGE_INTERVAL) {
                consequences.sleepDamageTicks = 0;
                hurt(player, properties, PSDamageTypes.IN_SLEEP, OVERDOSE_DAMAGE, true);
            }
        } else {
            consequences.sleepDamageTicks = 0;
        }
        return changed;
    }

    private static boolean cravings(ServerPlayer player, ConsequenceState consequences, SubstanceState state, SubstanceIndex index) {
        for (int s = 0; s < index.size(); s++) {
            if (state.woreOff(s) && listsCraving(index.get(s))) {
                consequences.start(Channel.CRAVING, 1f, CRAVING_TICKS);
                player.displayClientMessage(Component.translatable(CRAVING_MESSAGE), true);
                return true;
            }
        }
        return false;
    }

    /** True when the substance lists {@code cognitive/compulsive_redosing} (FS 4.9). */
    public static boolean listsCraving(Substance s) {
        for (EffectEntry entry : s.effects()) {
            if (entry.effect().equals(COMPULSIVE_REDOSING)) {
                return true;
            }
        }
        return false;
    }

    private static void smokersCough(ServerPlayer player, ConsequenceState consequences, SubstanceConfig cfg) {
        if (coughs(consequences, player.level().getGameTime(), cfg) && player.getRandom().nextFloat() < COUGH_CHANCE) {
            player.level().playSound(null, player, PSSounds.ENTITY_PLAYER_COUGH, player.getSoundSource(), 1f, 1f);
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, COUGH_SLOWNESS_TICKS, 0));
        }
    }

    /**
     * FS 4.5 damage type per pair: depressant + depressant is respiratory failure, stimulant + MAOI
     * or serotonergic (psychedelic) is a stroke, stimulant + stimulant is a heart attack, anything
     * else is an overdose.
     */
    static ResourceKey<DamageType> damageType(Substance a, Substance b) {
        if (in(a, "depressant") && in(b, "depressant")) {
            return PSDamageTypes.RESPIRATORY_FAILURE;
        }
        if ((in(a, "stimulant") && serotonergic(b)) || (in(b, "stimulant") && serotonergic(a))) {
            return PSDamageTypes.STROKE;
        }
        if (in(a, "stimulant") && in(b, "stimulant")) {
            return PSDamageTypes.HEART_ATTACK;
        }
        return PSDamageTypes.OVERDOSE;
    }

    private static boolean serotonergic(Substance s) {
        return in(s, "maoi") || in(s, "psychedelic");
    }

    private static boolean in(Substance s, String group) {
        return s.groups().contains(group);
    }

    /** Deals {@code amount} of {@code type}. Unless {@code lethal}, the damage stops at half a heart. */
    private static void hurt(ServerPlayer player, DrugProperties properties, ResourceKey<DamageType> type, float amount, boolean lethal) {
        float dealt = lethal ? amount : Math.min(amount, player.getHealth() - 1f);
        if (dealt > 0f) {
            player.hurtServer(player.level(), properties.damageOf(type), dealt);
        }
    }

    /** The pair risks of {@code index} ({@link InteractionResolver}), built once per index. */
    private static byte[][] risks(SubstanceIndex index) {
        if (riskIndex != index) {
            byte[][] matrix = new byte[index.size()][index.size()];
            for (int a = 0; a < index.size(); a++) {
                for (int b = 0; b < index.size(); b++) {
                    matrix[a][b] = (byte) InteractionResolver.risk(index.get(a), index.get(b)).map(Enum::ordinal).orElse(-1).intValue();
                }
            }
            riskMatrix = matrix;
            riskIndex = index;
        }
        return riskMatrix;
    }
}
