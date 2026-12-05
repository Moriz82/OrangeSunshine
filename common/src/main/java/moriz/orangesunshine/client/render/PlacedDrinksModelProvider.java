package moriz.orangesunshine.client.render;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The look of a drink placed on the ground (Lukas Tenbrink 2014, Sollace 2023).
 *
 * <p>Each placeable drink has two block-format models: {@code models/item/<id>_on_ground} (the
 * vessel) and {@code models/item/<id>_on_ground_fluid} (its contents, tinted with the fluid's
 * colour and scaled to the fill level). Item model definitions of the same names
 * ({@code items/<id>_on_ground.json}) make the game bake them. The renderer draws them through a
 * copy of the drink's stack whose {@code item_model} names that definition, with no display
 * transform, so the model's own coordinates are block coordinates.
 *
 * <p>{@code assets/orangesunshine/placeable_drinks.json} gives the stacking height and the
 * origin of the fluid scaling (in 1/16 block) of each drink.
 */
public final class PlacedDrinksModelProvider implements ResourceManagerReloadListener {
    public static final Identifier ID = OrangeSunshine.id("placeable_drinks");
    private static final Identifier CONFIG_LOCATION = OrangeSunshine.id("placeable_drinks.json");

    public static final PlacedDrinksModelProvider INSTANCE = new PlacedDrinksModelProvider();

    private volatile Map<Identifier, Entry> entries = Map.of();

    private PlacedDrinksModelProvider() {
    }

    /** Adds the provider as a client reload listener through {@link Services#client()}. */
    public static void register() {
        Services.client().registerReloadListener(ID, INSTANCE);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<Identifier, Entry> loaded = new HashMap<>();
        manager.getResource(CONFIG_LOCATION).ifPresent(resource -> {
            try (BufferedReader reader = resource.openAsReader()) {
                JsonObject root = GsonHelper.convertToJsonObject(JsonParser.parseReader(reader), "root");
                for (JsonElement element : GsonHelper.getAsJsonArray(root, "values")) {
                    JsonObject value = GsonHelper.convertToJsonObject(element, "values[i]");
                    Identifier id = Identifier.tryParse(GsonHelper.getAsString(value, "id"));
                    if (id == null) {
                        OrangeSunshine.LOGGER.warn("Invalid identifier in {}: {}", CONFIG_LOCATION, value);
                        continue;
                    }
                    loaded.put(id, new Entry(GsonHelper.getAsFloat(value, "height"), GsonHelper.getAsFloat(value, "fluid_origin")));
                }
            } catch (IOException | RuntimeException e) {
                OrangeSunshine.LOGGER.error("Could not load the client drinks file {}", CONFIG_LOCATION, e);
            }
        });
        entries = Map.copyOf(loaded);
    }

    public Optional<Entry> get(Item item) {
        return Optional.ofNullable(entries.get(BuiltInRegistries.ITEM.getKey(item)));
    }

    /** The item model definition of the vessel of a placed drink. */
    public static Identifier groundModel(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).withSuffix("_on_ground");
    }

    /** The item model definition of the contents of a placed drink. */
    public static Identifier groundFluidModel(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).withSuffix("_on_ground_fluid");
    }

    /**
     * Resolves the vessel and, when the drink holds more than 1 % fluid, its contents.
     *
     * @return the fill level, 0 when the fluid layer is empty
     */
    public float extract(ItemModelResolver resolver, ItemStack stack, Level level, int seed,
            ItemStackRenderState vessel, ItemStackRenderState fluid) {
        resolver.updateForTopItem(vessel, withModel(stack, groundModel(stack.getItem())), ItemDisplayContext.NONE, level, null, seed);
        float fill = FluidContainer.of(stack).getFillPercentage(stack);
        if (fill > 0.01F) {
            resolver.updateForTopItem(fluid, withModel(stack, groundFluidModel(stack.getItem())), ItemDisplayContext.NONE, level, null, seed);
            return fill;
        }
        fluid.clear();
        return 0;
    }

    /**
     * Submits a drink in block coordinates (0 to 1 on each axis of {@code matrices}). The fluid
     * is scaled on Y around the drink's fluid origin, as the original renderer did.
     */
    public void submit(Item item, ItemStackRenderState vessel, ItemStackRenderState fluid, float fill,
            PoseStack matrices, SubmitNodeCollector collector, int light, int overlay) {
        // The item transform moves the model by -0.5 on each axis. Undo it: the models are drawn
        // in block coordinates.
        matrices.pushPose();
        matrices.translate(0.5F, 0.5F, 0.5F);
        vessel.submit(matrices, collector, light, overlay, 0);
        matrices.popPose();

        if (fill > 0 && !fluid.isEmpty()) {
            float origin = get(item).orElse(Entry.DEFAULT).fluidOrigin() / 16F;
            matrices.pushPose();
            matrices.translate(0, origin, 0);
            matrices.scale(1, fill, 1);
            matrices.translate(0, -origin, 0);
            matrices.translate(0.5F, 0.5F, 0.5F);
            fluid.submit(matrices, collector, light, overlay, 0);
            matrices.popPose();
        }
    }

    private static ItemStack withModel(ItemStack stack, Identifier model) {
        ItemStack copy = stack.copy();
        copy.set(DataComponents.ITEM_MODEL, model);
        return copy;
    }

    /**
     * @param height      the height a drink on top of this one starts at (blocks)
     * @param fluidOrigin the height the fluid scales from (1/16 block)
     */
    public record Entry(float height, float fluidOrigin) {
        public static final Entry DEFAULT = new Entry(0.5F, 0F);
    }
}
