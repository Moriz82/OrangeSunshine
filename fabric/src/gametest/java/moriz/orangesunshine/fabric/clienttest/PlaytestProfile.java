package moriz.orangesunshine.fabric.clienttest;

import java.util.List;

import moriz.orangesunshine.test.PlaytestResults;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The dev-run profile of the playtests. {@code -PcommonMods=true} adds the common mods to the
 * runtime classpath ({@code fabric/build.gradle}) and sets the system property
 * {@code orangesunshine.playtest.commonMods} on the {@code clientGameTest} run.
 */
final class PlaytestProfile {
    /**
     * The mod ids of the Fabric common-mods set (Plan 1b Global Constraints). They must match the
     * {@code modLocalRuntime} list in {@code fabric/build.gradle}. The required libraries
     * (placeholder-api, mezzconfig) are left out.
     */
    private static final List<String> COMMON_MODS = List.of("sodium", "iris", "lithium", "modmenu", "jei", "jade", "appleskin");

    private PlaytestProfile() {
    }

    static boolean commonMods() {
        return PlaytestResults.commonModsProfile();
    }

    /** The common mods load with the profile and are absent without it. */
    static List<String> problems() {
        boolean expected = commonMods();
        return COMMON_MODS.stream()
                .filter(id -> FabricLoader.getInstance().isModLoaded(id) != expected)
                .map(id -> id + (expected ? " is not loaded with -PcommonMods=true" : " is loaded without -PcommonMods=true"))
                .toList();
    }
}
