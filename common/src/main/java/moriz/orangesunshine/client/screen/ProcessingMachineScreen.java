package moriz.orangesunshine.client.screen;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.screen.ProcessingMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * The screen of the five processing machines (fridge, compound extractor, compound compressor,
 * bunsen burner, tray), on their L16 textures ({@code textures/gui/<machine>_gui.png}). The filled arrow at the right edge of the
 * texture grows over the empty arrow with the progress.
 */
public class ProcessingMachineScreen extends AbstractContainerScreen<ProcessingMachineMenu> {
    private static final int ARROW_X = 90;
    private static final int ARROW_Y = 34;
    private static final int ARROW_U = 178;
    private static final int ARROW_V = 41;
    private static final int ARROW_WIDTH = 22;
    private static final int ARROW_HEIGHT = 17;

    private final Identifier texture;

    public ProcessingMachineScreen(ProcessingMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        Identifier block = menu.blockEntity.getBlockState().getBlock().builtInRegistryHolder().key().identifier();
        this.texture = OrangeSunshine.id("textures/gui/" + block.getPath() + "_gui.png");
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        context.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, imageWidth, imageHeight, 256, 256);
        if (menu.isProcessing()) {
            context.blit(RenderPipelines.GUI_TEXTURED, texture, x + ARROW_X, y + ARROW_Y, ARROW_U, ARROW_V,
                    menu.getScaledProgress(ARROW_WIDTH), ARROW_HEIGHT, 256, 256);
        }
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderTooltip(context, mouseX, mouseY);
    }
}
