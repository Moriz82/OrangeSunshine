package moriz.orangesunshine.network;

import net.minecraft.network.FriendlyByteBuf;

public interface HandledPacket<S> {
    void toBuffer(FriendlyByteBuf buffer);

    void handle(S sender);
}
