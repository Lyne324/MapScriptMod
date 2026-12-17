package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import io.github.lyne324.mapscript.script.ScriptCommand;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public final class MapClickPacket {
    private static final double MAX_COORDINATE = 30_000_000.0;
    private final double x;
    private final double z;
    private final int button;
    private final boolean expanded;

    public MapClickPacket(double x, double z, int button, boolean expanded) {
        this.x = x;
        this.z = z;
        this.button = button;
        this.expanded = expanded;
    }

    public static void encode(MapClickPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.z);
        buf.writeVarInt(packet.button);
        buf.writeBoolean(packet.expanded);
    }

    public static MapClickPacket decode(FriendlyByteBuf buf) {
        return new MapClickPacket(buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(MapClickPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            context.enqueueWork(() -> {
                if ((!packet.expanded && !ScriptCommand.isHandheldEnabled(sender))
                        || !NetworkHandler.allowMapClick(sender)
                        || !Double.isFinite(packet.x) || !Double.isFinite(packet.z)
                        || Math.abs(packet.x) > MAX_COORDINATE || Math.abs(packet.z) > MAX_COORDINATE
                        || packet.button < 0 || packet.button > 8) {
                    return;
                }
                double dx = packet.x - sender.getX();
                double dz = packet.z - sender.getZ();
                // The expanded map can cover a large arena, but never accept an
                // unbounded teleport-sized click from an untrusted client.
                if (!Double.isFinite(dx) || !Double.isFinite(dz)
                        || dx * dx + dz * dz > 4096.0 * 4096.0) {
                    return;
                }
                MapScript.STATE.dispatchMapClick(new MapState.MapClickEvent(
                        packet.x, packet.z, packet.button,
                        sender.getGameProfile().getName(), sender.getUUID(),
                        MapState.teamNameOf(sender), packet.expanded));
            });
        }
        context.setPacketHandled(true);
    }
}
