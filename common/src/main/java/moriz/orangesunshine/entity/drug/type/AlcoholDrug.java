package moriz.orangesunshine.entity.drug.type;

import moriz.orangesunshine.PSDamageTypes;
import moriz.orangesunshine.advancement.PSCriteria;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.util.MathUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public class AlcoholDrug extends SimpleDrug {
    private static final String HANGOVER_DUE = "hangoverDue";

    /** A dose came after the last night's sleep, so the next one can give a hangover. Saved. */
    private boolean hangoverDue;

    public AlcoholDrug(DrugType type, double decSpeed, double decSpeedPlus) {
        super(type, decSpeed, decSpeedPlus);
    }

    @Override
    public float viewWobblyness() {
        return (float)getActiveValue() * 0.5F;
    }

    @Override
    public float doubleVision() {
        return MathUtils.inverseLerp((float)getActiveValue(), 0.25f, 1);
    }

    @Override
    public float motionBlur() {
        return MathUtils.inverseLerp((float)getActiveValue(), 0.5f, 1) * 0.3F;
    }

    @Override
    public void update(DrugProperties drugProperties) {
        super.update(drugProperties);

        if (getActiveValue() > 0) {
            Player entity = drugProperties.asEntity();
            RandomSource random = entity.getRandom();

            double activeValue = getActiveValue();

            if ((entity.tickCount % 20) == 0) {
                double damageChance = (activeValue - 0.9F) * 2;

                if (entity.tickCount % 20 == 0 && random.nextFloat() < damageChance) {
                    entity.hurt(PSDamageTypes.create(entity.level(), PSDamageTypes.ALCOHOL_POSIONING), (int)((activeValue - 0.9f) * 50.0f + 4.0f));
                }
            }

            double motionEffect = Math.min(activeValue, 0.8);

            rotateEntityPitch(entity, Mth.sin(entity.tickCount / 600F * (float)Math.PI) / 2F * motionEffect * (random.nextFloat() + 0.5F));
            rotateEntityYaw(entity, Mth.cos(entity.tickCount / 500F * (float)Math.PI) / 1.3F * motionEffect * (random.nextFloat() + 0.5F));

            rotateEntityPitch(entity, Mth.sin(entity.tickCount / 180F * (float)Math.PI) / 3F * motionEffect * (random.nextFloat() + 0.5F));
            rotateEntityYaw(entity, Mth.cos(entity.tickCount / 150F * (float)Math.PI) / 2F * motionEffect * (random.nextFloat() + 0.5F));
        }
    }

    /**
     * A new dose of this drug's substance allows the next hangover (at most one per dose). The
     * server's dose path sets it ({@link DrugProperties#onDosed}), a night's sleep clears it.
     */
    @Override
    public void onDosed(DrugProperties drugProperties) {
        hangoverDue = true;
    }

    /**
     * The hangover (ruling P3-R49). Only the server rolls it, and only after a sleep that vanilla
     * counts toward skipping the night ({@link Player#isSleepingLongEnough}): lying down and
     * leaving at once gives nothing. The chance is the dosed tier of a dose not yet slept off
     * ({@link #dosedValue}), or the old drug value that {@code /drug} sets. The night's sleep uses
     * up the dose, whether the roll hits or not. A hit adds sleep deprivation and sends the hurt
     * animation and sound to the waking player and those near. Only an alcohol hangover grants the
     * advancement: kava shares this class.
     */
    @Override
    public void afterWakeUp(DrugProperties drugProperties) {
        Player player = drugProperties.asEntity();
        if (!(player instanceof ServerPlayer serverPlayer) || !player.isSleepingLongEnough()) {
            return;
        }
        double value = Math.max(getActiveValue(), hangoverDue ? dosedValue(drugProperties) : 0);
        hangoverDue = false;
        RandomSource random = player.getRandom();
        if (value > 0 && random.nextFloat() > (1 - value)) {
            serverPlayer.level().getChunkSource().sendToTrackingPlayersAndSelf(player,
                    new ClientboundHurtAnimationPacket(player.getId(), random.nextFloat() * 360));
            serverPlayer.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_HURT, player.getSoundSource(), 1, 1);
            drugProperties.addToDrug(DrugType.SLEEP_DEPRIVATION, 0.25F);
            if (getType() == DrugType.ALCOHOL) {
                PSCriteria.HANGOVER.trigger(player);
            }
        }
    }

    /**
     * The hangover strength from the substance of the same id. Only the client drives the old drug
     * from the substances ({@code LegacyDrugBridge}), so on the server the old drug stays at 0 after
     * a drink. This reads the dosed tier as the bridge does: the tier ordinal + 1 over the tier
     * count, so heavy is 1. 0 without a dose.
     */
    private double dosedValue(DrugProperties drugProperties) {
        int substance = SubstanceManager.current().indexOf(getType().id());
        if (substance < 0) {
            return 0;
        }
        return drugProperties.getSubstances().tier(substance)
                .map(tier -> (tier.ordinal() + 1) / (double) PotencyTier.values().length)
                .orElse(0d);
    }

    @Override
    public void fromNbt(CompoundTag compound) {
        super.fromNbt(compound);
        hangoverDue = compound.getBooleanOr(HANGOVER_DUE, false);
    }

    @Override
    public void toNbt(CompoundTag compound) {
        super.toNbt(compound);
        compound.putBoolean(HANGOVER_DUE, hangoverDue);
    }
}
