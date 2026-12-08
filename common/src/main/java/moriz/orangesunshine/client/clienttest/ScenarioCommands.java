package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.commands.CommandSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Runs a scenario command as the player and reports its failures (Task 6 review minor 7). Vanilla
 * {@code performPrefixedCommand} returns nothing: a failure reaches only the source's {@code sendFailure}, so the
 * command runs with a source that collects those messages. The scene setup removes and fills volumes that may
 * already be empty, so the "nothing changed" failures in {@link #NO_OP_FAILURES} are expected and do not count.
 */
public final class ScenarioCommands {
    /** Translation keys of failures that only mean "nothing to do". */
    static final Set<String> NO_OP_FAILURES = Set.of("commands.fill.failed", "commands.setblock.failed",
            "argument.entity.notfound.entity", "commands.forceload.added.failure", "commands.forceload.removed.failure",
            "commands.effect.clear.everything.failed");

    private ScenarioCommands() {
    }

    /**
     * Runs {@code command} (without a slash) as {@code player}. Server thread only. Returns the failure messages that
     * are not in {@link #NO_OP_FAILURES}, empty when the command worked.
     */
    public static List<String> run(MinecraftServer server, ServerPlayer player, String command) {
        Collector collector = new Collector();
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withSource(collector), command);
        List<String> failures = new ArrayList<>();
        for (Component message : collector.messages) {
            if (!NO_OP_FAILURES.contains(translationKey(message))) {
                failures.add(message.getString());
            }
        }
        return failures;
    }

    /** Throws an {@link AssertionError} naming {@code command} when {@code failures} is not empty. */
    public static void check(String command, List<String> failures) {
        if (!failures.isEmpty()) {
            throw new AssertionError("the scenario command \"" + command + "\" failed: " + String.join("; ", failures));
        }
    }

    /**
     * The translation key of a failure message. {@code sendFailure} wraps the message in an empty red component, so
     * the key is on the component or its first sibling. Empty when the message is not translatable.
     */
    static String translationKey(Component message) {
        if (message.getContents() instanceof TranslatableContents t) {
            return t.getKey();
        }
        for (Component sibling : message.getSiblings()) {
            String key = translationKey(sibling);
            if (!key.isEmpty()) {
                return key;
            }
        }
        return "";
    }

    /** Collects failure messages only: success feedback is not accepted, so it never reaches the list. */
    private static final class Collector implements CommandSource {
        private final List<Component> messages = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            messages.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return false;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }
}
