package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.ClientSetup;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class HandheldModePacket {
    private final boolean enabled;

    public HandheldModePacket(boolean enabled) {
        this.enabled = enabled;
    }

    public static void encode(HandheldModePacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.enabled);
    }

    public static HandheldModePacket decode(FriendlyByteBuf buf) {
        return new HandheldModePacket(buf.readBoolean());
    }

    public static void handle(HandheldModePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientSetup.setHandheldMode(packet.enabled));
        context.setPacketHandled(true);
    }
}
