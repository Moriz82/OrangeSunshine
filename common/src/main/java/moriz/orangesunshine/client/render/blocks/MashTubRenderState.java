package moriz.orangesunshine.client.render.blocks;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;

public class MashTubRenderState extends BlockEntityRenderState {
    /** The sprite of the fluid, or of the solid contents, {@code null} when there is no surface to draw. */
    @Nullable
    public TextureAtlasSprite surfaceSprite;
    public int surfaceColor = -1;
    /** The height of the drawn box: the fluid level, or half a block of solid contents. */
    public float boxHeight;
    /** The fluid height the ingredients float at (0.1 without fluid, as in the original). */
    public float fluidHeight;
    public float ticks;
    /** The floating ingredients of this frame are the first {@link #ingredientCount} entries. Entries are reused. */
    public final List<Ingredient> ingredients = new ArrayList<>();
    public int ingredientCount;

    /** The next ingredient to fill, reused when the tub held as many ingredients before. */
    public Ingredient nextIngredient() {
        if (ingredientCount == ingredients.size()) {
            ingredients.add(new Ingredient());
        }
        return ingredients.get(ingredientCount++);
    }

    public static final class Ingredient {
        public float x;
        public float z;
        public float rotation;
        /** The index of this copy among the copies of its item, which offsets its bobbing. */
        public int copy;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }
}
