package moriz.orangesunshine.client.screen;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.entity.MixingTableBlockEntity;
import moriz.orangesunshine.screen.MixingTableScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class MixingTableScreen extends AbstractContainerScreen<MixingTableScreenHandler> {
    private static final Identifier TEXTURE = OrangeSunshine.id("textures/gui/mixing_table.png");

    public MixingTableScreen(MixingTableScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelY = 1000;
        inventoryLabelY = 1000;
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;

        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, 256, 256);
        renderExtraInputSlots(context, x, y);

        renderProgressArrow(context, x, y);
    }

    /**
     * The texture has the frame of one input slot, the middle one. The frames of the other input
     * slots are copies of it.
     */
    private void renderExtraInputSlots(GuiGraphics context, int x, int y) {
        int middle = MixingTableScreenHandler.INPUT_X + MixingTableScreenHandler.SLOT_SIZE - 1;
        for (int slot = 0; slot < MixingTableBlockEntity.INPUT_SLOTS; slot++) {
            int frameX = MixingTableScreenHandler.INPUT_X + slot * MixingTableScreenHandler.SLOT_SIZE - 1;
            if (frameX != middle) {
                context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + frameX, y + 10, middle, 10,
                        MixingTableScreenHandler.SLOT_SIZE, MixingTableScreenHandler.SLOT_SIZE, 256, 256);
            }
        }
    }

    private void renderProgressArrow(GuiGraphics context, int x, int y) {
        if (menu.isCrafting()) {
            context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 85, y + 30, 176, 0, 8, menu.getScaledProgress(), 256, 256);
        }
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        renderTooltip(context, mouseX, mouseY);
    }
}
