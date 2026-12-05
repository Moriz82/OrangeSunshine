package moriz.orangesunshine.client.render.blocks;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public class DrinksRenderState extends BlockEntityRenderState {
    /** The drinks of this frame are the first {@link #count} entries. Entries are reused between frames. */
    public final List<Drink> drinks = new ArrayList<>();
    public int count;
    public BlockPos hitPos;
    public boolean hasDrinkAtHitPos;

    /** The next entry to fill, reused when the block held as many drinks before. */
    public Drink next() {
        if (count == drinks.size()) {
            drinks.add(new Drink());
        }
        return drinks.get(count++);
    }

    public static final class Drink {
        public float x;
        public float y;
        public float z;
        public float rotation;
        public Item item = Items.AIR;
        public float fill;
        public final ItemStackRenderState vessel = new ItemStackRenderState();
        public final ItemStackRenderState fluid = new ItemStackRenderState();
    }
}
