package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.ClientSetup;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class HandheldZoomPacket {
    private final double zoom;

    public HandheldZoomPacket(double zoom) {
        this.zoom = zoom;
    }

    public static void encode(HandheldZoomPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.zoom);
    }

    public static HandheldZoomPacket decode(FriendlyByteBuf buf) {
        return new HandheldZoomPacket(buf.readDouble());
    }

    public static void handle(HandheldZoomPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientSetup.setHandheldZoom(packet.zoom));
        context.setPacketHandled(true);
    }
}
