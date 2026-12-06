package moriz.orangesunshine.test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.mojang.authlib.GameProfile;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.network.MsgSubstanceDefinitions;
import moriz.orangesunshine.platform.NetworkHelper;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SecondaryLookup;
import moriz.orangesunshine.substance.Substance;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.SubstanceServerSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.item.ItemStack;

/**
 * GameTests for the data-driven substance definitions (Plan 3 Task 2): the reload listener, the
 * item and fluid lookups of {@link SubstanceIndex} and the client sync payload.
 */
final class SubstanceTests {
    static final String LOADED = "substances_loaded";
    static final String BLOTTER = "blotter_looks_up_lsd_common";
    static final String BONG = "bong_looks_up_off_hand";
    static final String MALFORMED = "malformed_substance_file_is_skipped";
    static final String PAYLOAD = "definitions_payload_round_trip";
    static final String SENT_ON_JOIN = "definitions_sent_on_join";
    static final String SOURIN_AIR = "sourin_air_also_doses_caffeine";
    static final String PEYOTE_JOINT = "peyote_joint_also_doses_nicotine";
    static final String BREAKTHROUGH_SWITCH = "server_evaluator_honours_switch";

    /** {@code ClientboundCustomPayloadPacket.MAX_PAYLOAD_SIZE}: a larger payload cannot reach the client. */
    private static final int MAX_PAYLOAD_SIZE = 1_048_576;

    private SubstanceTests() {
    }

    private static int index(String path) {
        return SubstanceManager.current().indexOf(OrangeSunshine.id(path));
    }

    private static Optional<DoseLookup> dose(int substance, Route route, PotencyTier tier, SecondaryLookup... also) {
        return Optional.of(new DoseLookup(substance, route, tier, List.of(also)));
    }

    static void substancesLoaded(GameTestHelper helper) {
        helper.assertValueEqual(SubstanceManager.current().size(), 36, "substances");
        helper.assertTrue(SubstanceManager.current().indexOf(OrangeSunshine.id("coccaine"))
                == SubstanceManager.current().indexOf(OrangeSunshine.id("cocaine")), "alias");
        helper.assertTrue(index("cocaine") >= 0, "cocaine is loaded");
        helper.succeed();
    }

    static void blotterLooksUpLsdCommon(GameTestHelper helper) {
        SubstanceIndex index = SubstanceManager.current();
        helper.assertValueEqual(dose(index("lsd"), Route.SUBLINGUAL, PotencyTier.COMMON),
                index.forItem(new ItemStack(PSItems.LSD_BLOTTER), ItemStack.EMPTY), "lsd_blotter");
        helper.assertValueEqual(dose(index("lsd"), Route.SUBLINGUAL, PotencyTier.COMMON),
                index.forItem(new ItemStack(PSItems.LSD_BLOTTER), new ItemStack(PSItems.DRIED_WEED_BUD)),
                "lsd_blotter ignores the off hand");
        helper.assertValueEqual(dose(index("caffeine"), Route.ORAL, PotencyTier.LIGHT),
                index.forFluid(OrangeSunshine.id("coffee"), 0), "coffee fluid");
        helper.assertValueEqual(Optional.empty(), index.forItem(ItemStack.EMPTY, ItemStack.EMPTY), "empty hands");
        helper.succeed();
    }

    /** FS 4.2: a sourin_air puff doses nicotine (smoked, light) and caffeine at threshold by caffeine's only route, oral. */
    static void sourinAirAlsoDosesCaffeine(GameTestHelper helper) {
        helper.assertValueEqual(dose(index("nicotine"), Route.SMOKED, PotencyTier.LIGHT,
                        new SecondaryLookup(index("caffeine"), Route.ORAL, PotencyTier.THRESHOLD)),
                SubstanceManager.current().forItem(new ItemStack(PSItems.SOURIN_AIR), ItemStack.EMPTY), "sourin_air");
        helper.succeed();
    }

    /** FS 4.2: a peyote_joint doses mescaline (smoked, light) and nicotine at threshold by nicotine's smoked route. */
    static void peyoteJointAlsoDosesNicotine(GameTestHelper helper) {
        helper.assertValueEqual(dose(index("mescaline"), Route.SMOKED, PotencyTier.LIGHT,
                        new SecondaryLookup(index("nicotine"), Route.SMOKED, PotencyTier.THRESHOLD)),
                SubstanceManager.current().forItem(new ItemStack(PSItems.PEYOTE_JOINT), ItemStack.EMPTY), "peyote_joint");
        helper.succeed();
    }

    static void bongLooksUpOffHand(GameTestHelper helper) {
        SubstanceIndex index = SubstanceManager.current();
        int cannabis = index("cannabis");
        helper.assertValueEqual(dose(cannabis, Route.SMOKED, PotencyTier.LIGHT),
                index.forItem(new ItemStack(PSItems.BONG), new ItemStack(PSItems.DRIED_WEED_BUD)), "bong + dried_weed_bud");
        helper.assertValueEqual(Optional.empty(), index.forItem(new ItemStack(PSItems.BONG), ItemStack.EMPTY), "bong, empty off hand");
        helper.assertValueEqual(Optional.empty(), index.forItem(new ItemStack(PSItems.BONG), new ItemStack(PSItems.LSD_BLOTTER)),
                "bong + an item it cannot smoke");
        helper.assertValueEqual(dose(cannabis, Route.SMOKED, PotencyTier.STRONG),
                index.forItem(new ItemStack(PSItems.RIG), new ItemStack(PSItems.WEED_EXTRACT)), "rig + weed_extract");
        helper.assertValueEqual(dose(cannabis, Route.ORAL, PotencyTier.STRONG),
                index.forItem(new ItemStack(PSItems.WEED_EXTRACT), ItemStack.EMPTY), "weed_extract eaten");
        helper.assertValueEqual(dose(index("dmt"), Route.SMOKED, PotencyTier.STRONG),
                index.forItem(new ItemStack(PSItems.SMOKING_PIPE), new ItemStack(PSItems.DMT)), "smoking_pipe + dmt");
        helper.succeed();
    }

    /**
     * Review Focus 2: a file that is not JSON and a file that does not decode are logged and
     * skipped, and the reload keeps the good file. A separate listener instance reads a resource
     * manager that holds the real {@code lsd.json} and two broken files, so the server's index
     * stays unchanged.
     */
    static void malformedSubstanceFileIsSkipped(GameTestHelper helper) {
        ResourceManager server = helper.getLevel().getServer().getResourceManager();
        Identifier lsdFile = OrangeSunshine.id("substance/lsd.json");
        Resource lsd = server.getResource(lsdFile).orElseThrow();
        Map<Identifier, Resource> files = Map.of(
                lsdFile, lsd,
                OrangeSunshine.id("substance/bad_value.json"), text(lsd.source(), "{\"routes\": \"not a list\"}"),
                OrangeSunshine.id("substance/not_json.json"), text(lsd.source(), "{\"routes\": ["));

        SubstanceManager listener = new SubstanceManager();
        ResourceManager manager = new FixedResourceManager(files);
        listener.apply(listener.prepare(manager, InactiveProfiler.INSTANCE), manager, InactiveProfiler.INSTANCE);

        helper.assertValueEqual(1, listener.index().size(), "substances after the reload");
        helper.assertValueEqual(0, listener.index().indexOf(OrangeSunshine.id("lsd")), "index of lsd");
        helper.assertValueEqual(36, SubstanceManager.current().size(), "server substances, unchanged");
        helper.succeed();
    }

    /** The payload with every loaded substance decodes to the same value, fits a custom payload and builds the client index. */
    // NeoForge deprecates this constructor in favour of its own overload, which common code cannot call.
    @SuppressWarnings("deprecation")
    static void definitionsPayloadRoundTrip(GameTestHelper helper) {
        List<Substance> all = SubstanceManager.current().substances();
        MsgSubstanceDefinitions message = new MsgSubstanceDefinitions(all, 2.5f, 600, false);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MsgSubstanceDefinitions.STREAM_CODEC.encode(buf, message);
        int size = buf.readableBytes();
        MsgSubstanceDefinitions decoded = MsgSubstanceDefinitions.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(message, decoded, "round trip");
        helper.assertValueEqual(0, buf.readableBytes(), "bytes left after decoding");
        helper.assertValueEqual(36, decoded.substances().size(), "substances in the payload");
        helper.assertTrue(size < MAX_PAYLOAD_SIZE, "payload size " + size + " is below " + MAX_PAYLOAD_SIZE);
        SubstanceIndex decodedIndex = SubstanceIndex.of(decoded.substances());
        helper.assertValueEqual(dose(index("alcohol"), Route.ORAL, PotencyTier.STRONG),
                decodedIndex.forFluid(OrangeSunshine.id("wheat"), 2), "distillation tier after the round trip");
        helper.assertValueEqual(dose(index("nicotine"), Route.SMOKED, PotencyTier.LIGHT,
                        new SecondaryLookup(index("caffeine"), Route.ORAL, PotencyTier.THRESHOLD)),
                decodedIndex.forItem(new ItemStack(PSItems.SOURIN_AIR), ItemStack.EMPTY), "secondary dose after the round trip");

        helper.assertValueEqual(2.5f, decoded.timeScale(), "time scale after the round trip");
        helper.assertValueEqual(600, decoded.minActiveTicks(), "minimum active ticks after the round trip");
        helper.assertValueEqual(false, decoded.breakthroughs(), "breakthrough switch after the round trip");
        helper.assertTrue(decodedIndex.get(index("dmt")).breakthrough().isPresent(), "dmt breakthrough style after the round trip");

        try {
            SubstanceManager.acceptFromServer(decoded.substances(), decoded.timeScale(), decoded.minActiveTicks(), decoded.breakthroughs());
            SubstanceIndex client = SubstanceManager.client();
            helper.assertValueEqual(all, client.substances(), "client substances");
            helper.assertValueEqual(index("cocaine"), client.indexOf(OrangeSunshine.id("coccaine")), "client alias");
            helper.assertValueEqual(2.5f, SubstanceManager.clientTiming().clampedTimeScale(), "client time scale");
            helper.assertValueEqual(600, SubstanceManager.clientTiming().minActiveTicks, "client minimum active ticks");
            helper.assertValueEqual(false, SubstanceManager.clientTiming().breakthroughs, "client breakthrough switch");
        } finally {
            // The client copy is static. A server test must not leave its definitions behind.
            SubstanceManager.resetClient();
        }
        helper.succeed();
    }

    /**
     * A joining player receives the definitions once, through the loader's data pack sync event.
     * The mock player joins through {@code PlayerList.placeNewPlayer} and leaves in the same tick.
     * {@link RecordingNetworkHelper} records the sends, because a mock player has no client.
     */
    static void definitionsSentOnJoin(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-substance-sync"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());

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
            List<MsgSubstanceDefinitions> sent = recorder.sentTo(player, MsgSubstanceDefinitions.class);
            helper.assertValueEqual(1, sent.size(), "MsgSubstanceDefinitions payloads sent to the joining player");
            helper.assertValueEqual(SubstanceManager.current().substances(), sent.get(0).substances(), "substances in the payload");
            // Note 8a: the client ticks its copy with the server's FS 3.2 timing.
            SubstanceConfig config = OrangeSunshine.getConfig().balancing.substances;
            helper.assertValueEqual(config.clampedTimeScale(), sent.get(0).timeScale(), "time scale in the payload");
            helper.assertValueEqual(config.minActiveTicks, sent.get(0).minActiveTicks(), "minimum active ticks in the payload");
            // Owner decision P4-R6: the server's breakthrough switch reaches the client with the definitions.
            helper.assertValueEqual(config.breakthroughs, sent.get(0).breakthroughs(), "breakthrough switch in the payload");
        } finally {
            server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /**
     * Owner decision P4-R6: the server source honours {@code breakthroughs}. A heavy dmt dose runs on
     * server ticks into its peak, where it writes {@code visual/breakthrough} and the DMT style; with
     * the switch off the same state writes neither. The mock player is not in the player list, so the
     * test ticks it with {@link DoseEngine#tickPlayer}. The limit is
     * {@link PSGameTests#BREAKTHROUGH_MAX_TICKS}.
     */
    static void serverEvaluatorHonoursSwitch(GameTestHelper helper) {
        ServerPlayer player = DoseTests.mockPlayer(helper);
        SubstanceState state = DrugProperties.of(player).getSubstances();
        int dmt = index("dmt");
        Route route = SubstanceManager.current().get(dmt).routes().get(0).route();
        DoseEngine.applyDose(player, new DoseLookup(dmt, route, PotencyTier.HEAVY, List.of()));
        SubstanceServerSource source = new SubstanceServerSource();
        TickSteps.run(helper, List.of(() -> {
            DoseEngine.tickPlayer(player);
            return state.phase(dmt) == Phase.PEAK;
        }), () -> {
            SubstanceConfig config = OrangeSunshine.getConfig().balancing.substances;
            boolean saved = config.breakthroughs;
            try {
                MutableEffectIntensities out = new MutableEffectIntensities();
                config.breakthroughs = true;
                source.write(player, out);
                helper.assertTrue(out.get(Effects.BREAKTHROUGH) > 0f, "visual/breakthrough at the heavy dmt peak, got " + out.get(Effects.BREAKTHROUGH));
                helper.assertValueEqual(BreakthroughStyle.DMT.ordinal(), out.breakthroughStyle(), "breakthrough style with the switch on");

                config.breakthroughs = false;
                out.clear();
                source.write(player, out);
                helper.assertValueEqual(0f, out.get(Effects.BREAKTHROUGH), "visual/breakthrough with the switch off");
                helper.assertValueEqual(-1, out.breakthroughStyle(), "breakthrough style with the switch off");
                helper.assertTrue(out.get(Effects.COLOUR_ENHANCEMENT) > 0f, "the other dmt effects still act with the switch off");
            } finally {
                config.breakthroughs = saved;
            }
            helper.succeed();
        });
    }

    private static Resource text(PackResources pack, String content) {
        return new Resource(pack, () -> new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }

    /** A resource manager that lists a fixed set of files. */
    private record FixedResourceManager(Map<Identifier, Resource> files) implements ResourceManager {
        @Override
        public Set<String> getNamespaces() {
            return files.keySet().stream().map(Identifier::getNamespace).collect(Collectors.toSet());
        }

        @Override
        public Optional<Resource> getResource(Identifier id) {
            return Optional.ofNullable(files.get(id));
        }

        @Override
        public List<Resource> getResourceStack(Identifier id) {
            return getResource(id).stream().toList();
        }

        @Override
        public Map<Identifier, Resource> listResources(String path, Predicate<Identifier> filter) {
            return files.entrySet().stream()
                    .filter(entry -> entry.getKey().getPath().startsWith(path + "/") && filter.test(entry.getKey()))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        }

        @Override
        public Map<Identifier, List<Resource>> listResourceStacks(String path, Predicate<Identifier> filter) {
            return listResources(path, filter).entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, entry -> List.of(entry.getValue())));
        }

        @Override
        public Stream<PackResources> listPacks() {
            return files.values().stream().map(Resource::source).distinct();
        }
    }
}
