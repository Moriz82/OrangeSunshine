package moriz.orangesunshine;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;

public interface PSGameRules {
    String DO_SLEEP_DEPRIVATION_NAME = "orangesunshine:do_sleep_deprivation";
    GameRuleCategory DO_SLEEP_DEPRIVATION_CATEGORY = GameRuleCategory.SPAWNING;
    boolean DO_SLEEP_DEPRIVATION_DEFAULT = false;
    Holder<GameRule<Boolean>> DO_SLEEP_DEPRIVATION = new Holder<>();

    /**
     * Registers a boolean game rule the way {@code GameRules.registerBoolean} does in 1.21.11.
     * That method is private, but the {@link GameRule} constructor and the game rule registry are public.
     */
    private static GameRule<Boolean> registerBoolean(String name, GameRuleCategory category, boolean defaultValue) {
        return Registry.register(BuiltInRegistries.GAME_RULE, name, new GameRule<>(
                category,
                GameRuleType.BOOL,
                BoolArgumentType.bool(),
                GameRuleTypeVisitor::visitBoolean,
                Codec.BOOL,
                value -> value ? 1 : 0,
                defaultValue,
                FeatureFlagSet.of()));
    }

    static void bootstrap() {
        if (DO_SLEEP_DEPRIVATION.value == null) {
            DO_SLEEP_DEPRIVATION.value = registerBoolean(
                    DO_SLEEP_DEPRIVATION_NAME,
                    DO_SLEEP_DEPRIVATION_CATEGORY,
                    DO_SLEEP_DEPRIVATION_DEFAULT
            );
        }
    }

    static GameRule<Boolean> sleepDeprivationRule() {
        if (DO_SLEEP_DEPRIVATION.value == null) {
            throw new IllegalStateException("Game rule not initialized: " + DO_SLEEP_DEPRIVATION_NAME);
        }
        return DO_SLEEP_DEPRIVATION.value;
    }

    final class Holder<T> {
        private T value;
    }
}
