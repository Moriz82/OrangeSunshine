package moriz.orangesunshine.platform;

import java.nio.file.Path;
import java.util.function.BiFunction;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public interface PlatformHelper {
    String loaderName();

    boolean isModLoaded(String modId);

    boolean isDevelopmentEnvironment();

    Path configDir();

    /**
     * Creates a menu type with no required features.
     * Vanilla keeps the {@link MenuType} constructor private. Both loaders make it public.
     */
    <T extends AbstractContainerMenu> MenuType<T> createMenuType(BiFunction<Integer, Inventory, T> factory);
}
