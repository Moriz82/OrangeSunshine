package moriz.orangesunshine.client.screen;

import java.util.List;

import moriz.orangesunshine.block.entity.FlaskBlockEntity;
import moriz.orangesunshine.platform.ClientHelper;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.screen.PSScreenHandlers;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * The menu screen registrations, as plain data. {@link #register()} hands them to the
 * loader through {@link Services#client()}.
 */
public interface PSScreens {
    record Entry<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>>(
            MenuType<? extends M> type, Factory<M, U> constructor) {}

    /**
     * Same shape as {@code MenuScreens.ScreenConstructor}, which vanilla keeps package-private.
     */
    @FunctionalInterface
    interface Factory<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> {
        U create(M menu, Inventory inventory, Component title);
    }

    static List<Entry<?, ?>> entries() {
        return List.of(
                entry(PSScreenHandlers.DRYING_TABLE, DryingTableScreen::new),
                entry(PSScreenHandlers.BARREL, BarrelScreen::new),
                entry(PSScreenHandlers.DISTILLERY, DistilleryScreen::new),
                entry(PSScreenHandlers.FLASK, FlaskScreen<FlaskBlockEntity>::new),
                entry(PSScreenHandlers.MASH_TUB, MushTubScreen::new),
                entry(PSScreenHandlers.MORTAR_PESTLE, MortarPestleScreen::new),
                entry(PSScreenHandlers.MIXING_TABLE, MixingTableScreen::new),
                entry(PSScreenHandlers.FRIDGE, ProcessingMachineScreen::new),
                entry(PSScreenHandlers.COMPOUND_EXTRACTOR, ProcessingMachineScreen::new),
                entry(PSScreenHandlers.COMPOUND_COMPRESSOR, ProcessingMachineScreen::new),
                entry(PSScreenHandlers.BUNSEN_BURNER, ProcessingMachineScreen::new),
                entry(PSScreenHandlers.TRAY, ProcessingMachineScreen::new)
        );
    }

    /** Registers every menu screen through {@link Services#client()}. */
    static void register() {
        ClientHelper client = Services.client();
        entries().forEach(entry -> register(client, entry));
    }

    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
            ClientHelper client, Entry<M, U> entry) {
        client.registerMenuScreen(entry.type(), entry.constructor());
    }

    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> Entry<M, U> entry(
            MenuType<? extends M> type, Factory<M, U> constructor) {
        return new Entry<>(type, constructor);
    }
}
