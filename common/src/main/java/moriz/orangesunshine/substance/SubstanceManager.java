package moriz.orangesunshine.substance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.network.Channel;
import moriz.orangesunshine.network.MsgSubstanceDefinitions;
import moriz.orangesunshine.platform.Services;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads the substance files ({@code data/<namespace>/substance/*.json}) on every data pack load and
 * reload. A file that is not JSON or does not decode is logged and skipped (vanilla
 * {@link SimpleJsonResourceReloadListener}). The server index is {@link #current()}. Each player
 * receives the definitions in {@link MsgSubstanceDefinitions} when they join and after a reload,
 * and the client keeps its own index ({@link #client()}).
 */
public final class SubstanceManager extends SimpleJsonResourceReloadListener<Substance> {
    public static final Identifier ID = OrangeSunshine.id("substances");
    public static final String DIRECTORY = "substance";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final SubstanceManager SERVER = new SubstanceManager();

    private static volatile SubstanceIndex client = SubstanceIndex.EMPTY;

    private volatile SubstanceIndex index = SubstanceIndex.EMPTY;

    /** Creates a listener with its own index. The game uses one instance; tests create their own. */
    public SubstanceManager() {
        super(Substance.CODEC, FileToIdConverter.json(DIRECTORY));
    }

    /** Registers the server reload listener and the client sync. Runs once during mod initialization. */
    public static void bootstrap() {
        Services.platform().registerServerReloadListener(ID, SERVER);
        Services.events().onDatapackSync(player -> Channel.sendToPlayer(player, new MsgSubstanceDefinitions(current().substances())));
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

    /** The substances that the server sent to this client. */
    public static SubstanceIndex client() {
        return client;
    }

    /** Client side: replaces the client index with the definitions from {@link MsgSubstanceDefinitions}. */
    public static void acceptFromServer(List<Substance> substances) {
        client = SubstanceIndex.of(substances);
    }
}
