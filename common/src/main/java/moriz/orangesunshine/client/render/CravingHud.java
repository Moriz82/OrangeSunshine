package moriz.orangesunshine.client.render;

import org.jetbrains.annotations.Nullable;

import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.substance.ConsequenceState.Channel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The craving HUD icon (FS 4.10 compulsive redosing): an empty syringe in the bottom-right corner
 * while the local player's {@link Channel#CRAVING} flag runs. The server sets the flag when a dose
 * of a craving substance wears off.
 */
public final class CravingHud {
    private static final int ICON_SIZE = 16;
    private static final int MARGIN = 4;
    @Nullable
    private static ItemStack icon;

    private CravingHud() {
    }

    public static void render(GuiGraphics context, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || !DrugProperties.of(player).getConsequences().isActive(Channel.CRAVING)) {
            return;
        }
        if (icon == null) {
            icon = new ItemStack(PSItems.SYRINGE);
        }
        context.renderItem(icon, width - ICON_SIZE - MARGIN, height - ICON_SIZE - MARGIN);
    }
}
