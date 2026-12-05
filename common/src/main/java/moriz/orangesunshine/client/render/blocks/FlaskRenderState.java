package moriz.orangesunshine.client.render.blocks;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;

public class FlaskRenderState extends BlockEntityRenderState {
    /** The sprite of the fluid in the flask, {@code null} when the flask is empty. */
    @Nullable
    public TextureAtlasSprite fluidSprite;
    public int fluidColor;
    public float fluidLevel;
}
