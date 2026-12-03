package moriz.orangesunshine.test;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.network.MsgDrugProperties;
import moriz.orangesunshine.network.MsgHallucinate;
import moriz.orangesunshine.platform.NetworkHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Server GameTests shared by both loaders. Each test is a static method that receives the
 * {@link GameTestHelper} and must call {@link GameTestHelper#succeed()} within
 * {@link #MAX_TICKS} ticks. Add every test to {@link #ALL}:
 * <ul>
 *   <li>NeoForge registers every entry as a test function and test instance
 *       ({@code moriz.orangesunshine.neoforge.NeoForgeGameTests}).</li>
 *   <li>Fabric needs a {@code @GameTest} stub with the camel-case name of the entry in
 *       {@code moriz.orangesunshine.fabric.FabricGameTests}. The Fabric run fails if a stub is
 *       missing.</li>
 * </ul>
 * Run them with {@code ./gradlew :fabric:runGametest :neoforge:runGameTestServer}.
 */
public final class PSGameTests {
    /** Fabric's {@code @GameTest} default. NeoForge uses the same limit. */
    public static final int MAX_TICKS = 20;

    /** The LSD dose (desired value) the drug state tests apply. */
    private static final double LSD_DOSE = 0.75;
    /** The LSD level (active value) the save and load test applies. */
    private static final double LSD_ACTIVE = 0.5;

    /** A test: {@code name} is its snake-case id path (the test id is {@code orangesunshine:<name>} on NeoForge). */
    public record Entry(String name, Consumer<GameTestHelper> test) {
    }

    public static final List<Entry> ALL = List.of(
            new Entry("smoke_mod_loaded", PSGameTests::smokeModLoaded),
            new Entry("drug_payload_codec_round_trip", PSGameTests::drugPayloadCodecRoundTrip),
            new Entry("drug_properties_save_load_round_trip", PSGameTests::drugPropertiesSaveLoadRoundTrip),
            new Entry("sync_on_join_sends_full_state", PSGameTests::syncOnJoinSendsFullState));

    private PSGameTests() {
    }

    /** Returns the entry named {@code name}. */
    public static Entry get(String name) {
        return ALL.stream()
                .filter(entry -> entry.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no GameTest named " + name));
    }

    static void smokeModLoaded(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(OrangeSunshine.id("joint")),
                "item orangesunshine:joint is registered");
        helper.succeed();
    }

    /** Both clientbound payloads decode to the value that was encoded. */
    static void drugPayloadCodecRoundTrip(GameTestHelper helper) {
        assertRoundTrip(helper, MsgDrugProperties.STREAM_CODEC, MsgDrugProperties.sample());
        assertRoundTrip(helper, MsgHallucinate.STREAM_CODEC, MsgHallucinate.sample());
        helper.succeed();
    }

    private static <T> void assertRoundTrip(GameTestHelper helper, StreamCodec<RegistryFriendlyByteBuf, T> codec, T message) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        codec.encode(buf, message);
        helper.assertValueEqual(message, codec.decode(buf), "round trip");
        helper.assertValueEqual(0, buf.readableBytes(), "bytes left after decoding " + message.getClass().getSimpleName());
    }

    /** Drug state survives saving a player and loading the data into a fresh player (Review Focus 3). */
    static void drugPropertiesSaveLoadRoundTrip(GameTestHelper helper) {
        Player original = helper.makeMockPlayer(GameType.SURVIVAL);
        DrugProperties saved = DrugProperties.of(original);
        saved.setDrugValue(DrugType.LSD, LSD_DOSE);
        ((SimpleDrug) saved.getDrug(DrugType.LSD)).setActiveValue(LSD_ACTIVE);

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        original.saveWithoutId(output);
        CompoundTag playerData = output.buildResult();
        helper.assertTrue(playerData.contains("orangesunshine_drug_properties"), "player data has orangesunshine_drug_properties");

        Player reloaded = helper.makeMockPlayer(GameType.SURVIVAL);
        reloaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), playerData));
        DrugProperties loaded = DrugProperties.of(reloaded);
        SimpleDrug lsd = (SimpleDrug) loaded.getDrug(DrugType.LSD);
        helper.assertValueEqual(LSD_DOSE, lsd.getDesiredValue(), "LSD desired level after load");
        helper.assertValueEqual(LSD_ACTIVE, lsd.getActiveValue(), "LSD active level after load");
        helper.assertValueEqual(saved.toNbt(), loaded.toNbt(), "drug state after load");
        helper.succeed();
    }

    /**
     * A player who joins while under a drug receives the full drug state at once (Review Focus 2).
     * The mock player joins through {@code PlayerList.placeNewPlayer}, so the loader's real join
     * event fires. {@link RecordingNetworkHelper} records the sends, because a mock player has no client.
     */
    static void syncOnJoinSendsFullState(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        DrugProperties.of(player).setDrugValue(DrugType.LSD, LSD_DOSE);

        NetworkHelper network = Services.network();
        RecordingNetworkHelper recorder = new RecordingNetworkHelper(network);
        Services.overrideForTest(NetworkHelper.class, recorder);
        try {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
        } finally {
            Services.overrideForTest(NetworkHelper.class, network);
        }

        try {
            List<MsgDrugProperties> sent = recorder.sentTo(player, MsgDrugProperties.class);
            helper.assertValueEqual(1, sent.size(), "MsgDrugProperties payloads sent to the joining player");
            MsgDrugProperties message = sent.get(0);
            helper.assertValueEqual(player.getId(), message.entityId(), "entity id in the payload");
            helper.assertValueEqual(DrugProperties.of(player).toNbt(), message.compound(), "drug state in the payload");
            double lsdDose = message.compound().getCompoundOrEmpty("Drugs")
                    .getCompoundOrEmpty(DrugType.LSD.id().toString())
                    .getDoubleOr("effect", 0);
            helper.assertValueEqual(LSD_DOSE, lsdDose, "LSD dose in the payload");
        } finally {
            server.getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
