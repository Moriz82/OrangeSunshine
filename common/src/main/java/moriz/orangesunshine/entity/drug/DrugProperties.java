package moriz.orangesunshine.entity.drug;

import moriz.orangesunshine.entity.drug.type.SimpleDrug;

import moriz.orangesunshine.*;
import moriz.orangesunshine.entity.*;
import moriz.orangesunshine.entity.drug.hallucination.HallucinationManager;
import moriz.orangesunshine.entity.drug.influence.DrugInfluence;
import moriz.orangesunshine.entity.drug.sound.DrugMusicManager;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.mixin.MixinLivingEntity;
import moriz.orangesunshine.network.Channel;
import moriz.orangesunshine.network.MsgDrugProperties;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.LegacyDrugBridge;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.ConsequenceState;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.util.NbtSerialisable;
import moriz.orangesunshine.PSDamageTypes;
import moriz.orangesunshine.PSSounds;
import moriz.orangesunshine.ParticleHelper;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.RealityRiftEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.Function;
import java.util.stream.*;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public class DrugProperties implements NbtSerialisable {
    public static final Identifier DRUG_EFFECT_ID = OrangeSunshine.id("drug_effect");
    /** The key of the {@link SubstanceState} in the saved and sent drug state. */
    private static final String SUBSTANCES_KEY = "substances";
    /** The key of the {@link ConsequenceState} in the saved and sent drug state. */
    private static final String CONSEQUENCES_KEY = "consequences";

    private final Map<DrugType, Drug> drugs = DrugType.REGISTRY.stream().collect(Collectors.toMap(Function.identity(), DrugType::create));
    private final List<DrugInfluence> influences = new ArrayList<>();
    private final SubstanceState substances = new SubstanceState();
    private final ConsequenceState consequences = new ConsequenceState();
    /** Client side: drives the old drugs from {@link #substances} until Plan 4 removes the old shaders. */
    private final LegacyDrugBridge legacyBridge = new LegacyDrugBridge();

    private boolean dirty;

    private final HallucinationManager hallucinations = new HallucinationManager(this);
    private final DrugMusicManager soundManager = new DrugMusicManager(this);

    private int timeBreathingSmoke;
    @Nullable
    private Vector3f breathSmokeColor;

    private final Player entity;

    private final Stomach stomach;

    public DrugProperties(Player entity) {
        this.entity = entity;
        this.stomach = new Stomach(this);
    }

    public static DrugProperties of(Player player) {
        return ((DrugPropertiesContainer)player).getDrugProperties();
    }

    public static Stream<DrugProperties> stream(Entity entity) {
        if (entity instanceof DrugPropertiesContainer c) {
            return Stream.of(c.getDrugProperties());
        }
        return Stream.empty();
    }

    public static Optional<DrugProperties> of(Entity entity) {
        if (entity instanceof DrugPropertiesContainer c) {
            return Optional.of(c.getDrugProperties());
        }
        return Optional.empty();
    }

    public Player asEntity() {
        return entity;
    }

    public DamageSource damageOf(ResourceKey<DamageType> type) {
        return PSDamageTypes.create(entity.level(), type);
    }

    public Stomach getStomach() {
        return stomach;
    }

    public void markDirty() {
        dirty = true;
    }

    public HallucinationManager getHallucinations() {
        return hallucinations;
    }

    public DrugMusicManager getMusicManager() {
        return soundManager;
    }

    public Drug getDrug(DrugType type) {
        if (type == null) {
            throw new IllegalArgumentException("getDrug needs a drug type, got null");
        }
        return drugs.computeIfAbsent(type, DrugType::create);
    }

    public float getDrugValue(DrugType type) {
        if (!drugs.containsKey(type)) {
            return 0F;
        }
        return (float) getDrug(type).getActiveValue();
    }

    public boolean isDrugActive(DrugType type) {
        return drugs.containsKey(type) && getDrugValue(type) > Mth.EPSILON;
    }

    public boolean isTripping() {
        float f = getModifier(Drug.MOVEMENT_HALLUCINATION_STRENGTH)
                + getModifier(Drug.CONTEXTUAL_HALLUCINATION_STRENGTH)
                + getModifier(Drug.COLOR_HALLUCINATION_STRENGTH);
        return f > 0.7F;
    }

    public void addToDrug(DrugType type, double effect) {
        getDrug(type).addToDesiredValue(effect);
        markDirty();
        OrangeSunshine.LOGGER.debug("[OrangeSunshine] addToDrug {} +{} → desiredNow={} side={}",
                type.id().getPath(),
                String.format("%.4f", effect),
                String.format("%.4f", getDrugValue(type)),
                entity.level().isClientSide() ? "CLIENT" : "SERVER");
    }

    public void setDrugValue(DrugType type, double effect) {
        getDrug(type).setDesiredValue(effect);
        markDirty();
    }

    public void addToDrug(DrugInfluence influence) {
        influences.add(influence);
        markDirty();
    }

    public void addAll(Iterable<DrugInfluence> influences) {
        influences.forEach(influence -> this.influences.add(influence.clone()));
        markDirty();
    }

    /**
     * The player's substance state, sized to the substances of this side ({@link SubstanceManager#current()}
     * on the server, {@link SubstanceManager#client()} on the client). Doses go through
     * {@link DoseEngine#applyDose}.
     */
    public SubstanceState getSubstances() {
        substances.resize(substanceIndex());
        return substances;
    }

    /** The consequences around the player's doses (Plan 3 Task 6). The drug state payload carries them. */
    public ConsequenceState getConsequences() {
        return consequences;
    }

    private SubstanceIndex substanceIndex() {
        return entity.level().isClientSide() ? SubstanceManager.client() : SubstanceManager.current();
    }

    public Collection<Drug> getAllDrugs() {
        return drugs.values();
    }

    public Set<DrugType> getAllDrugNames() {
        return drugs.keySet();
    }

    public void startBreathingSmoke(int time, Vector3f color) {
        this.breathSmokeColor = color;
        this.timeBreathingSmoke = time + 10; //10 is the time spent breathing in
        markDirty();

        entity.level().playSound(entity, entity, PSSounds.ENTITY_PLAYER_BREATH, SoundSource.PLAYERS, 0.02F, 1.5F);
    }

    public boolean isBreathingSmoke() {
        return timeBreathingSmoke > 0;
    }

    public int getAge() {
        return entity.tickCount;
    }

    public void onTick() {
        if (entity.tickCount % 5 == 0) { //4 times / sec is enough
            influences.removeIf(influence -> {
                if (influence.update(this)) {
                    markDirty();
                    return true;
                }
                return false;
            });
        }

        if (entity.getUseItem().is(PSItems.BONG) && entity.getRandom().nextInt(3) == 0) {
            entity.playSound(PSSounds.BONG_HIT, 1, 1);
        }

        drugs.values().forEach(drug -> drug.update(this));
        tickSubstances();

        stomach.onTick();
        soundManager.update();

        RandomSource random = entity.getRandom();

        if (entity.level().isClientSide()) {
            hallucinations.update();

            if (entity.onGround() && random.nextFloat() < getModifier(Drug.JUMP_CHANCE)) {
                ((MixinLivingEntity)entity).invokeJump();
            }

            if (!entity.swinging && random.nextFloat() < getModifier(Drug.PUNCH_CHANCE)) {
                entity.swing(InteractionHand.MAIN_HAND);
            }
        } else {
            if (random.nextFloat() < getModifier(Drug.DROWSYNESS)) {
                entity.causeFoodExhaustion(0.05F);
            }
        }

        if (isBreathingSmoke()) {
            timeBreathingSmoke--;

            if (timeBreathingSmoke > 10 && entity.level().isClientSide()) {
                Vec3 look = entity.getViewVector(1);

                if (random.nextInt(2) == 0) {
                    float s = random.nextFloat() * 0.05f + 0.2f;
                    ParticleHelper.spawnColoredParticle(entity, breathSmokeColor, look, s, 6.0f);
                    ParticleHelper.spawnColoredParticle(entity, breathSmokeColor, look, s, 6.0f);
                    ParticleHelper.spawnColoredParticle(entity, breathSmokeColor, look, s, 6.0f);
                }

                if (random.nextInt(5) == 0) {
                    float s = random.nextFloat() * 0.05f + 0.1f;
                    ParticleHelper.spawnColoredParticle(entity, breathSmokeColor, look, s, 10.5f);
                    ParticleHelper.spawnColoredParticle(entity, breathSmokeColor, look, s, 10.5f);
                    ParticleHelper.spawnColoredParticle(entity, breathSmokeColor, look, s, 10.5f);
                }
            }
        }

        changeDrugModifierMultiply(entity, Attributes.MOVEMENT_SPEED, getModifier(Drug.SPEED));
        changeDrugModifierMultiply(entity, Attributes.ATTACK_SPEED, getModifier(Drug.SPEED));

        // Verbose periodic log: every 100 ticks (5 s) log non-zero drugs + pending influence count
        if (entity.tickCount % 100 == 0 && OrangeSunshine.LOGGER.isDebugEnabled()) {
            long nonZero = drugs.values().stream().filter(d -> d.getActiveValue() > 0.001).count();
            if (nonZero > 0 || !influences.isEmpty()) {
                OrangeSunshine.LOGGER.debug("[OrangeSunshine] tick={} side={} activeDrugs={} pendingInfluences={}",
                        entity.tickCount,
                        entity.level().isClientSide() ? "CLIENT" : "SERVER",
                        nonZero, influences.size());
                drugs.forEach((type, drug) -> {
                    if (drug.getActiveValue() > 0.001) {
                        OrangeSunshine.LOGGER.debug("[OrangeSunshine]   {} act={}", type.id().getPath(),
                                String.format("%.4f", drug.getActiveValue()));
                    }
                });
                influences.forEach(inf -> OrangeSunshine.LOGGER.debug("[OrangeSunshine]   influence {} delay={} remaining={}",
                        inf.getDrugType() != null ? inf.getDrugType().id().getPath() : "null",
                        inf.getDelay(),
                        String.format("%.4f", inf.getMaxInfluence())));
            }
        }

        if (!entity.level().isClientSide() && OrangeSunshine.getConfig().balancing.randomTicksUntilRiftSpawn > 0) {
            if (random.nextInt(OrangeSunshine.getConfig().balancing.randomTicksUntilRiftSpawn) == 0) {
                RealityRiftEntity.spawn(entity);
            }
        }
    }

    /**
     * Ticks the substances. The server ticks them through {@link DoseEngine#tickPlayer}. The client
     * advances its copy between payloads with the server's timing, so its timeline curve moves every
     * tick (FS 3.4), and drives the old drugs through {@link LegacyDrugBridge} for the old shaders.
     */
    private void tickSubstances() {
        if (entity instanceof ServerPlayer player) {
            DoseEngine.tickPlayer(player);
        } else if (entity.level().isClientSide()) {
            SubstanceState state = getSubstances();
            if (state.isActive()) {
                state.tick(SubstanceManager.client(), SubstanceManager.clientTiming());
            }
            consequences.tick();
            applyLegacyBridge();
        }
    }

    /** The value the substances give the old drug {@code type} on this side ({@link LegacyDrugBridge#drive}). */
    public float legacyDrive(DrugType type) {
        return LegacyDrugBridge.drive(getSubstances(), substanceIndex(), type);
    }

    /** Drives the old drugs from the substances through {@link LegacyDrugBridge}. Client side, each tick and after each payload. */
    public void applyLegacyBridge() {
        legacyBridge.apply(getSubstances(), substanceIndex(), this);
    }

    /**
     * Client side: applies a {@code MsgDrugProperties}. The payload replaces the old drugs with the
     * server's, where every bridged drug is 0 because only the client runs the bridge, so the bridge
     * runs again at once (ruling P3-R14).
     */
    public void acceptSync(CompoundTag tag) {
        fromNbt(tag);
        applyLegacyBridge();
    }

    /**
     * Registers the drug state sync. A player receives the full state when they join, respawn or
     * change dimension. After that, the state is sent only when it changed (the dirty flag), at
     * the end of the server tick. The state follows the player into the new player object when
     * they leave the End, but not when they respawn after death ({@link #copyFrom}).
     */
    public static void bootstrap() {
        Services.events().onPlayerCopy((oldPlayer, newPlayer, alive) -> of(newPlayer).copyFrom(of(oldPlayer), alive));
        Services.events().onPlayerJoin(player -> of(player).sendCapabilities());
        Services.events().onPlayerRespawnOrChangeDimension(player -> of(player).sendCapabilities());
        Services.events().onServerTickEnd(server -> server.getPlayerList().getPlayers().forEach(player -> of(player).syncIfDirty()));
    }

    /** Sends the state if it changed since the last send. */
    public void syncIfDirty() {
        if (dirty) {
            sendCapabilities();
        }
    }

    /** Sends the full state to this player and to every player tracking them, and clears the dirty flag. */
    public void sendCapabilities() {
        if (!entity.level().isClientSide() && entity instanceof ServerPlayer serverPlayer) {
            dirty = false;
            // log non-zero drug values being synced
            drugs.forEach((type, drug) -> {
                if (drug.getActiveValue() > 0.001 || ((drug instanceof moriz.orangesunshine.entity.drug.type.SimpleDrug sd) && sd.getDesiredValue() > 0.001)) {
                    OrangeSunshine.LOGGER.debug("[OrangeSunshine] S2C sync {} act={} des={}",
                            type.id().getPath(),
                            String.format("%.3f", drug.getActiveValue()),
                            (drug instanceof moriz.orangesunshine.entity.drug.type.SimpleDrug sd2)
                                    ? String.format("%.3f", sd2.getDesiredValue()) : "?");
                }
            });
            Channel.sendToTracking(serverPlayer, new MsgDrugProperties(this));
            substances.markSent();
        }
    }

    @Override
    public void fromNbt(CompoundTag tagCompound) {
        CompoundTag drugData = tagCompound.getCompoundOrEmpty("Drugs");
        drugs.clear();
        drugData.keySet().forEach(key -> {
            Identifier id = Identifier.tryParse(key);
            if (id != null) {
                DrugType.REGISTRY.getOptional(id).ifPresent(type -> getDrug(type).fromNbt(drugData.getCompoundOrEmpty(key)));
            }
        });
        influences.clear();
        for (Tag tag : tagCompound.getListOrEmpty("drugInfluences")) {
            if (tag instanceof CompoundTag influenceTag) {
                DrugInfluence.loadFromNbt(influenceTag).ifPresent(this::addToDrug);
            }
        }
        stomach.fromNbt(tagCompound.getCompoundOrEmpty("stomach"));
        SubstanceIndex index = substanceIndex();
        if (tagCompound.contains(SUBSTANCES_KEY)) {
            substances.fromNbt(tagCompound.getCompoundOrEmpty(SUBSTANCES_KEY), index);
        } else {
            substances.fromNbt(new CompoundTag(), index);
            migrateLegacyDrugs(drugData, index);
        }
        consequences.fromNbt(tagCompound.getCompoundOrEmpty(CONSEQUENCES_KEY));
        dirty = false;
    }

    /**
     * An R or L16 save has the drug map {@code Drugs} and no substance state (Review Focus 1). Each
     * active drug becomes one common dose of its substance on the substance's first route. Its id
     * resolves through the FS 14 substance aliases ({@code coccaine} is cocaine), and ids that name
     * one substance dose it once. Inactive drugs and drugs with no substance (game-only states) dose
     * nothing. The old value of every drug whose id names a substance goes to 0, also when another id
     * already dosed that substance.
     */
    private void migrateLegacyDrugs(CompoundTag drugData, SubstanceIndex index) {
        boolean[] migrated = new boolean[index.size()];
        for (String key : drugData.keySet()) {
            Identifier id = Identifier.tryParse(key);
            int substance = id == null ? -1 : index.indexOf(id);
            if (substance < 0) {
                continue;
            }
            CompoundTag drug = drugData.getCompoundOrEmpty(key);
            if (!migrated[substance] && Math.max(drug.getDoubleOr("effect", 0), drug.getDoubleOr("effectActive", 0)) > Mth.EPSILON) {
                migrated[substance] = true;
                substances.dose(substance, index.get(substance).routes().get(0).route(), PotencyTier.COMMON, SubstanceState.MAX_UNITS);
            }
            // Final review A M-2: the old drug of the same id stops, so its old effects do not run
            // next to the new dose. This holds for every id of the substance, not only the one that
            // dosed it. Game-only states have no substance and keep their value.
            DrugType.REGISTRY.getOptional(id).ifPresent(type -> {
                Drug old = getDrug(type);
                old.setDesiredValue(0);
                if (old instanceof SimpleDrug simple) {
                    simple.setActiveValue(0);
                }
            });
        }
    }

    @Override
    public void toNbt(CompoundTag compound) {
        CompoundTag drugsComp = new CompoundTag();
        drugs.forEach((key, drug) -> {
            drugsComp.put(key.id().toString(), drug.toNbt());
        });
        compound.put("Drugs", drugsComp);

        ListTag influenceTagList = new ListTag();
        for (DrugInfluence influence : influences) {
            influenceTagList.add(influence.toNbt());
        }
        compound.put("drugInfluences", influenceTagList);
        compound.put("stomach", stomach.toNbt());

        // FS 3.4: the tolerance decay applies when the state is saved or sent.
        substances.decayTolerance(entity.level().getGameTime(), OrangeSunshine.getConfig().balancing.substances.clampedTimeScale());
        CompoundTag substanceTag = new CompoundTag();
        substances.toNbt(substanceTag);
        compound.put(SUBSTANCES_KEY, substanceTag);
        CompoundTag consequenceTag = new CompoundTag();
        consequences.toNbt(consequenceTag);
        compound.put(CONSEQUENCES_KEY, consequenceTag);
    }

    /**
     * Copies the state of the old player object. Leaving the End ({@code alive}) keeps everything.
     * Death clears the doses and keeps the substance tolerance (Review Focus 3). The copy sends
     * nothing: the game sets the new player's entity id after the copy, and the respawn hook
     * ({@link #bootstrap}) sends the state with that id (ruling P3-R13).
     */
    public void copyFrom(DrugProperties old, boolean alive) {
        substances.copyFrom(old.substances);
        consequences.copyFrom(old.consequences);
        if (alive) {
            influences.clear();
            influences.addAll(old.influences);
            drugs.clear();
            drugs.putAll(old.drugs);
            timeBreathingSmoke = old.timeBreathingSmoke;
            breathSmokeColor = old.breathSmokeColor;
            dirty = true;
        } else {
            substances.clearDoses();
            consequences.clearEffects();
        }
    }

    public boolean onAwoken() {
        // A copy: a drug's wake-up may add another drug to the map.
        List<Drug> awoken = List.copyOf(drugs.values());
        awoken.forEach(drug -> drug.onWakeUp(this));
        awoken.forEach(drug -> drug.afterWakeUp(this));
        influences.clear();
        dirty = true;

        // TODO: Implement longer sleeping/comas
        return true;
    }

    /** Tells the old drug with the id of {@code substance} that a dose of it changed the substance state ({@link Drug#onDosed}). */
    public void onDosed(Identifier substance) {
        DrugType.REGISTRY.getOptional(substance).ifPresent(type -> getDrug(type).onDosed(this));
    }

    public Optional<Component> trySleep(BlockPos pos) {
        return getAllDrugs().stream().flatMap(drug -> drug.trySleep(pos).stream()).findFirst();
    }

    public float getModifier(Drug.AggregateModifier modifier) {
        return modifier.get(this);
    }

    private void changeDrugModifierMultiply(LivingEntity entity, Holder<Attribute> attribute, double value) {
        // 2: ret *= 1.0 + value
        changeDrugModifier(entity, attribute, value - 1.0, Operation.ADD_MULTIPLIED_TOTAL);
    }

    private void changeDrugModifier(LivingEntity entity, Holder<Attribute> attribute, double value, Operation operation) {
        AttributeInstance speedInstance = entity.getAttribute(attribute);
        if (speedInstance == null) {
            return;
        }
        speedInstance.removeModifier(DRUG_EFFECT_ID);
        speedInstance.addOrUpdateTransientModifier(new AttributeModifier(DRUG_EFFECT_ID, value, operation));
    }
}
