package moriz.orangesunshine.network;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the full drug state ({@link DrugProperties#toNbt()}) of a player entity.
 */
public record MsgDrugProperties(int entityId, CompoundTag compound) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MsgDrugProperties> TYPE =
            new CustomPacketPayload.Type<>(OrangeSunshine.id("drug_properties"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MsgDrugProperties> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MsgDrugProperties::entityId,
            ByteBufCodecs.COMPOUND_TAG, MsgDrugProperties::compound,
            MsgDrugProperties::new);

    public MsgDrugProperties(DrugProperties properties) {
        this(properties.asEntity().getId(), properties.toNbt());
    }

    /** A payload with fixed values in every field, for the codec GameTest. */
    public static MsgDrugProperties sample() {
        CompoundTag lsd = new CompoundTag();
        lsd.putDouble("effect", 0.75);
        lsd.putDouble("effectActive", 0.5);
        lsd.putBoolean("locked", true);
        lsd.putInt("ticksActive", 1200);
        CompoundTag drugs = new CompoundTag();
        drugs.put("orangesunshine:lsd", lsd);
        CompoundTag compound = new CompoundTag();
        compound.put("Drugs", drugs);
        compound.put("drugInfluences", new ListTag());
        compound.put("stomach", new CompoundTag());
        return new MsgDrugProperties(42, compound);
    }

    @Override
    public Type<MsgDrugProperties> type() {
        return TYPE;
    }
}
