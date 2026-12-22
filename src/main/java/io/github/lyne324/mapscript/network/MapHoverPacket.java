package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import io.github.lyne324.mapscript.script.ScriptCommand;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class MapHoverPacket {
    private static final double MAX_COORDINATE = 30_000_000.0;
    private final double x;
    private final double z;
    private final boolean expanded;

    public MapHoverPacket(double x, double z, boolean expanded) {
        this.x = x;
        this.z = z;
        this.expanded = expanded;
    }

    public static void encode(MapHoverPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.z);
        buf.writeBoolean(packet.expanded);
    }

    public static MapHoverPacket decode(FriendlyByteBuf buf) {
        return new MapHoverPacket(buf.readDouble(), buf.readDouble(), buf.readBoolean());
    }

    public static void handle(MapHoverPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            context.enqueueWork(() -> {
                if ((!packet.expanded && !ScriptCommand.isHandheldEnabled(sender))
                        || !NetworkHandler.allowMapHover(sender)
                        || !Double.isFinite(packet.x) || !Double.isFinite(packet.z)
                        || Math.abs(packet.x) > MAX_COORDINATE || Math.abs(packet.z) > MAX_COORDINATE) {
                    return;
                }
                double dx = packet.x - sender.getX();
                double dz = packet.z - sender.getZ();
                if (!Double.isFinite(dx) || !Double.isFinite(dz)
                        || dx * dx + dz * dz > 4096.0 * 4096.0) {
                    return;
                }
                MapScript.STATE.dispatchMapHover(new MapState.MapHoverEvent(
                        packet.x, packet.z,
                        sender.getGameProfile().getName(), sender.getUUID(),
                        MapState.teamNameOf(sender), packet.expanded));
            });
        }
        context.setPacketHandled(true);
    }
}
