package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.MapScript;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NetworkHandler {
    private static final String VERSION = "8";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MapScript.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals
    );
    private static final Map<UUID, Long> LAST_CLICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_HOVER = new ConcurrentHashMap<>();

    private NetworkHandler() {}

    public static void init() {
        CHANNEL.registerMessage(0, MapStatePacket.class, MapStatePacket::encode, MapStatePacket::decode,
                MapStatePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, MapClickPacket.class, MapClickPacket::encode, MapClickPacket::decode,
                MapClickPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, HandheldModePacket.class, HandheldModePacket::encode, HandheldModePacket::decode,
                HandheldModePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, HandheldZoomPacket.class, HandheldZoomPacket::encode, HandheldZoomPacket::decode,
                HandheldZoomPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, MapHoverPacket.class, MapHoverPacket::encode, MapHoverPacket::decode,
                MapHoverPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sendToPlayer(ServerPlayer player, MapStatePacket packet) {
        CHANNEL.sendTo(packet, player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static void sendHandheldMode(ServerPlayer player, boolean enabled) {
        CHANNEL.sendTo(new HandheldModePacket(enabled), player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static void sendHandheldZoom(ServerPlayer player, double zoom) {
        CHANNEL.sendTo(new HandheldZoomPacket(zoom), player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static boolean allowMapClick(ServerPlayer player) {
        long now = System.nanoTime();
        Long previous = LAST_CLICK.put(player.getUUID(), now);
        return previous == null || now - previous >= 75_000_000L;
    }

    public static boolean allowMapHover(ServerPlayer player) {
        long now = System.nanoTime();
        Long previous = LAST_HOVER.put(player.getUUID(), now);
        return previous == null || now - previous >= 90_000_000L;
    }
}
