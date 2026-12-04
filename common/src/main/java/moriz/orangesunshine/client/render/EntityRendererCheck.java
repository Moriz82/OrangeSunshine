package moriz.orangesunshine.client.render;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;

/**
 * Checks after each client resource reload that every entity type of this mod has a renderer.
 * The client draws every entity it tracks, and an entity without a renderer crashes it with a
 * {@code NullPointerException} in {@code EntityRenderDispatcher.shouldRender}.
 *
 * <p>It logs {@value #OK_MARKER} or, at ERROR, {@value #FAIL_MARKER} with the ids that have no
 * renderer. The client smoke ({@code dev-tools/run_client_smoke.sh}) fails on the second marker.
 * Client reload listeners of mods run after the vanilla ones on both loaders, so the
 * dispatcher has already built its renderers when this runs.
 */
public final class EntityRendererCheck implements ResourceManagerReloadListener {
    public static final Identifier ID = OrangeSunshine.id("entity_renderer_check");
    public static final String OK_MARKER = "ENTITY_RENDERER_CHECK_OK";
    public static final String FAIL_MARKER = "ENTITY_RENDERER_CHECK_FAIL";

    /** Adds the check as a client reload listener through {@link Services#client()}. */
    public static void register() {
        Services.client().registerReloadListener(ID, new EntityRendererCheck());
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        if (!hasRenderer(dispatcher, EntityType.PIG)) {
            OrangeSunshine.LOGGER.error("[OrangeSunshine] {} the entity renderers are not built yet (no renderer for minecraft:pig)", FAIL_MARKER);
            return;
        }

        List<Identifier> checked = new ArrayList<>();
        List<Identifier> missing = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!OrangeSunshine.MOD_ID.equals(id.getNamespace())) {
                continue;
            }
            checked.add(id);
            if (!hasRenderer(dispatcher, type)) {
                missing.add(id);
            }
        }

        if (missing.isEmpty()) {
            OrangeSunshine.LOGGER.info("[OrangeSunshine] {} {} entity types have a renderer: {}", OK_MARKER, checked.size(), checked);
        } else {
            OrangeSunshine.LOGGER.error("[OrangeSunshine] {} no renderer for {}", FAIL_MARKER, missing);
        }
    }

    private static boolean hasRenderer(EntityRenderDispatcher dispatcher, EntityType<?> type) {
        EntityRenderState state = new EntityRenderState();
        state.entityType = type;
        return dispatcher.getRenderer(state) != null;
    }
}
