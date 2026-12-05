package moriz.orangesunshine.substance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.network.Channel;
import moriz.orangesunshine.network.MsgSubstanceDefinitions;
import moriz.orangesunshine.platform.Services;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;

/**
 * Loads the substance files ({@code data/<namespace>/substance/*.json}) on every data pack load and
 * reload. A file that is not JSON or does not decode is logged and skipped (vanilla
 * {@link SimpleJsonResourceReloadListener}). The server index is {@link #current()}. Each player
 * receives the definitions in {@link MsgSubstanceDefinitions} when they join and after a reload,
 * and the client keeps its own index ({@link #client()}) and the server's timing
 * ({@link #clientTiming()}) until it disconnects ({@link #resetClient()}).
 */
public final class SubstanceManager extends SimpleJsonResourceReloadListener<Substance> {
    public static final Identifier ID = OrangeSunshine.id("substances");
    public static final String DIRECTORY = "substance";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final SubstanceManager SERVER = new SubstanceManager();

    private static volatile SubstanceIndex client = SubstanceIndex.EMPTY;
    private static volatile SubstanceConfig clientTiming = new SubstanceConfig();

    private volatile SubstanceIndex index = SubstanceIndex.EMPTY;

    /** Creates a listener with its own index. The game uses one instance; tests create their own. */
    public SubstanceManager() {
        super(Substance.CODEC, FileToIdConverter.json(DIRECTORY));
    }

    /** Registers the server reload listener and the client sync. Runs once during mod initialization. */
    public static void bootstrap() {
        Services.platform().registerServerReloadListener(ID, SERVER);
        Services.events().onDatapackSync(player -> Channel.sendToPlayer(player, definitionsPayload()));
    }

    /** The definitions payload: the server's substances and the FS 3.2 timing of its config. */
    public static MsgSubstanceDefinitions definitionsPayload() {
        SubstanceConfig config = OrangeSunshine.getConfig().balancing.substances;
        return new MsgSubstanceDefinitions(current().substances(), config.clampedTimeScale(), config.minActiveTicks);
    }

    @Override
    public Map<Identifier, Substance> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return super.prepare(manager, profiler);
    }

    /** Builds the index from the decoded files. Each substance takes its id from its file path. */
    @Override
    public void apply(Map<Identifier, Substance> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Substance> substances = new ArrayList<>(files.size());
        files.forEach((id, substance) -> substances.add(substance.withId(id)));
        index = SubstanceIndex.of(substances);
        LOGGER.info("Loaded {} substances", index.size());
    }

    /** The index of this listener. */
    public SubstanceIndex index() {
        return index;
    }

    /** The server's substances. Empty until the data packs are loaded. */
    public static SubstanceIndex current() {
        return SERVER.index;
    }

    /** The substances of the side of {@code level}: {@link #client()} on the client, {@link #current()} on the server. */
    public static SubstanceIndex forLevel(Level level) {
        return level.isClientSide() ? client : SERVER.index;
    }

    /** The substances that the server sent to this client. */
    public static SubstanceIndex client() {
        return client;
    }

    /**
     * The FS 3.2 timing that the server sent: {@code timeScale} and {@code minActiveTicks}. The client
     * ticks its substance states with it. Its other fields keep their defaults and mean nothing here.
     */
    public static SubstanceConfig clientTiming() {
        return clientTiming;
    }

    /** Client side: replaces the client index and timing with those of a {@link MsgSubstanceDefinitions}. */
    public static void acceptFromServer(List<Substance> substances, float timeScale, int minActiveTicks) {
        SubstanceConfig timing = new SubstanceConfig();
        timing.timeScale = timeScale;
        timing.minActiveTicks = minActiveTicks;
        clientTiming = timing;
        client = SubstanceIndex.of(substances);
    }

    /**
     * Client side: forgets the server's definitions and timing when the client disconnects, so the
     * next server starts from no definitions until its own payload arrives.
     */
    public static void resetClient() {
        client = SubstanceIndex.EMPTY;
        clientTiming = new SubstanceConfig();
    }
}
