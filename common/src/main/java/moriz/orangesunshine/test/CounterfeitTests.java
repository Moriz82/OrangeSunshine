package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.item.PSDataComponents;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.item.PillItem;
import moriz.orangesunshine.substance.PotencyTooltip;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * GameTests for counterfeit PERC-30 (FS 4.7, judgment call 19): laced and genuine pills look the
 * same until the first use from a stack, and a laced pill adds fentanyl.
 */
final class CounterfeitTests {
    static final String LACED_PERC_30 = "laced_perc30_reveals_only_after_use";

    private CounterfeitTests() {
    }

    private static int index(String path) {
        return SubstanceManager.current().indexOf(OrangeSunshine.id(path));
    }

    /** A mock player that records its action-bar messages. */
    private static ServerPlayer recordingPlayer(GameTestHelper helper, List<Component> overlay) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-pill"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                if (actionBar) {
                    overlay.add(message);
                }
            }
        };
        // The test server's default game mode gives infinite materials; the pill count must drop.
        player.getAbilities().instabuild = false;
        ItemDoseTests.reset(player);
        return player;
    }

    private static ItemStack pills(PSDataComponents.PillContents contents) {
        ItemStack stack = new ItemStack(PSItems.PERC_30, 3);
        stack.set(PSDataComponents.PILL_CONTENTS, contents);
        return stack;
    }

    /** Every tooltip line the stack shows on a normal tooltip, the potency line of the client listener included. */
    private static List<Component> tooltip(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        List<Component> lines = new ArrayList<>(stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), player, TooltipFlag.NORMAL));
        lines.addAll(PotencyTooltip.lines(stack, ItemStack.EMPTY, SubstanceManager.current()));
        return lines;
    }

    private static boolean hasKey(List<Component> lines, String key) {
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key));
    }

    /** Uses one pill of {@code stack} and returns what is left in the hand. */
    private static ItemStack useOne(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ItemDoseTests.useOnce(helper, player);
        return player.getMainHandItem();
    }

    static void lacedPerc30RevealsOnlyAfterUse(GameTestHelper helper) {
        List<Component> overlay = new ArrayList<>();
        ServerPlayer player = recordingPlayer(helper, overlay);
        SubstanceState state = DrugProperties.of(player).getSubstances();
        int oxycodone = index("oxycodone");
        int fentanyl = index("fentanyl");

        ItemStack genuine = new ItemStack(PSItems.PERC_30, 3);
        List<Component> genuineTooltip = tooltip(helper, player, genuine);
        helper.assertTrue(hasKey(genuineTooltip, PotencyTooltip.POTENCY), "genuine tooltip has the potency line: " + genuineTooltip);
        for (PSDataComponents.PillContents contents : PSDataComponents.PillContents.values()) {
            helper.assertValueEqual(genuineTooltip, tooltip(helper, player, pills(contents)), "tooltip of " + contents + " pills before the first use");
        }

        ItemStack genuineRest = useOne(helper, player, genuine);
        helper.assertTrue(state.units(oxycodone) > 0f, "genuine pill doses oxycodone");
        helper.assertValueEqual(0f, state.units(fentanyl), "genuine pill has no fentanyl");
        helper.assertTrue(genuineRest.get(PSDataComponents.PILL_CONTENTS_KNOWN) == null, "genuine rest stays unknown");
        helper.assertValueEqual(0L, ConsequenceTests.countKey(overlay, PillItem.LACED_MESSAGE), "laced messages after a genuine pill");

        ItemDoseTests.reset(player);
        ItemStack lacedRest = useOne(helper, player, pills(PSDataComponents.PillContents.FENTANYL));
        helper.assertTrue(state.units(oxycodone) > 0f, "laced pill doses oxycodone");
        helper.assertTrue(state.units(fentanyl) > 0f, "laced pill doses fentanyl");
        helper.assertValueEqual(2, lacedRest.getCount(), "pills left after one use");
        helper.assertValueEqual(Boolean.TRUE, lacedRest.get(PSDataComponents.PILL_CONTENTS_KNOWN), "rest of the stack is known");
        helper.assertValueEqual(1L, ConsequenceTests.countKey(overlay, PillItem.LACED_MESSAGE), "laced message after the laced pill");
        helper.assertTrue(hasKey(tooltip(helper, player, lacedRest), PillItem.CONTENTS_FENTANYL), "known stack shows its contents");

        SubstanceConfig config = OrangeSunshine.getConfig().balancing.substances;
        float chance = config.counterfeitLaceChance;
        try {
            config.counterfeitLaceChance = 0f;
            ItemDoseTests.reset(player);
            ItemStack unknownRest = useOne(helper, player, pills(PSDataComponents.PillContents.UNKNOWN));
            helper.assertValueEqual(0f, state.units(fentanyl), "unknown pill at lace chance 0 has no fentanyl");
            helper.assertTrue(unknownRest.get(PSDataComponents.PILL_CONTENTS_KNOWN) == null, "unknown rest stays unknown");

            config.counterfeitLaceChance = 1f;
            ItemDoseTests.reset(player);
            unknownRest = useOne(helper, player, pills(PSDataComponents.PillContents.UNKNOWN));
            helper.assertTrue(state.units(fentanyl) > 0f, "unknown pill at lace chance 1 doses fentanyl");
            helper.assertValueEqual(Boolean.TRUE, unknownRest.get(PSDataComponents.PILL_CONTENTS_KNOWN), "laced unknown rest is known");
            helper.assertValueEqual(PSDataComponents.PillContents.FENTANYL, unknownRest.get(PSDataComponents.PILL_CONTENTS),
                    "laced unknown rest holds fentanyl, so the contents line stays true");
        } finally {
            config.counterfeitLaceChance = chance;
        }
        helper.succeed();
    }
}
