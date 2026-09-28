package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class MapStatePacket {
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_STRING_LENGTH = 256;
    private static final int MAX_ENTRIES = 4096;
    private static final int MAX_POINTS = 1024;
    public final List<MapState.Icon> icons;
    public final List<MapState.Shape> shapes;
    public final List<MapState.EntityRule> entityRules;
    public final String rotationMode;
    public final float fixedRotation;
    public final double offsetX;
    public final double offsetZ;

    private MapStatePacket(List<MapState.Icon> icons, List<MapState.Shape> shapes, List<MapState.EntityRule> entityRules,
                           String rotationMode,
                           float fixedRotation, double offsetX, double offsetZ) {
        this.icons = icons;
        this.shapes = shapes;
        this.entityRules = entityRules;
        this.rotationMode = rotationMode;
        this.fixedRotation = fixedRotation;
        this.offsetX = offsetX;
        this.offsetZ = offsetZ;
    }

    public static MapStatePacket from(MapState state, net.minecraft.server.level.ServerPlayer player) {
        List<MapState.Icon> icons = state.icons.values().stream()
                .filter(icon -> state.visibleTo(icon, player)).toList();
        List<MapState.Shape> shapes = state.shapes.values().stream()
                .filter(shape -> state.scopeMatches(shape.visibleTo(), player)).toList();
        MapScript.LOGGER.info("Building MapScript packet for {} (icons={}, shapes={}, entityRules={})",
                player.getGameProfile().getName(), icons.size(), shapes.size(), state.entityRules.size());
        return new MapStatePacket(
                icons,
                shapes,
                List.copyOf(state.entityRules.values()),
                state.rotationMode, state.fixedRotation, state.offsetX, state.offsetZ
        );
    }

    public static void encode(MapStatePacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(FORMAT_VERSION);
        buf.writeVarInt(packet.icons.size());
        for (MapState.Icon icon : packet.icons) {
            writeString(buf, icon.id());
            buf.writeDouble(icon.x());
            buf.writeDouble(icon.z());
            writeString(buf, icon.iconKey());
            buf.writeFloat(icon.scale());
            buf.writeFloat(icon.rotation());
            writeString(buf, icon.visibleTo());
        }
        buf.writeVarInt(packet.shapes.size());
        for (MapState.Shape shape : packet.shapes) {
            writeString(buf, shape.id());
            writeString(buf, shape.type());
            buf.writeVarInt(shape.points().size());
            for (MapState.Point point : shape.points()) {
                buf.writeDouble(point.x());
                buf.writeDouble(point.z());
            }
            buf.writeInt(shape.color());
            buf.writeFloat(shape.fillAlpha());
            buf.writeFloat(shape.lineWidth());
            writeString(buf, shape.visibleTo());
        }
        buf.writeVarInt(packet.entityRules.size());
        for (MapState.EntityRule rule : packet.entityRules) {
            writeString(buf, rule.target());
            buf.writeBoolean(rule.visible());
            writeString(buf, rule.overrideIconKey());
            writeString(buf, rule.visibleTo());
        }
        writeString(buf, packet.rotationMode);
        buf.writeFloat(packet.fixedRotation);
        buf.writeDouble(packet.offsetX);
        buf.writeDouble(packet.offsetZ);
    }

    public static MapStatePacket decode(FriendlyByteBuf buf) {
        int version = buf.readVarInt();
        if (version != FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported MapScript state packet version: " + version);
        }
        List<MapState.Icon> icons = new ArrayList<>();
        int iconCount = readCount(buf, "icon");
        for (int i = 0; i < iconCount; i++) {
            String id = readString(buf);
            double x = buf.readDouble();
            double z = buf.readDouble();
            String iconKey = readString(buf);
            float scale = buf.readFloat();
            float rotation = buf.readFloat();
            String visibleTo = readString(buf);
            icons.add(new MapState.Icon(id, x, z, iconKey, scale, rotation, visibleTo));
        }
        List<MapState.Shape> shapes = new ArrayList<>();
        int shapeCount = readCount(buf, "shape");
        for (int i = 0; i < shapeCount; i++) {
            String id = readString(buf);
            String type = readString(buf);
            List<MapState.Point> points = new ArrayList<>();
            int pointCount = buf.readVarInt();
            if (pointCount < 0 || pointCount > MAX_POINTS) {
                throw new IllegalArgumentException("Invalid MapScript shape point count: " + pointCount);
            }
            for (int j = 0; j < pointCount; j++) {
                points.add(new MapState.Point(buf.readDouble(), buf.readDouble()));
            }
            int color = buf.readInt();
            float fillAlpha = buf.readFloat();
            float lineWidth = buf.readFloat();
            shapes.add(new MapState.Shape(id, type, points, color, fillAlpha, lineWidth, readString(buf)));
        }
        List<MapState.EntityRule> entityRules = new ArrayList<>();
        int entityRuleCount = readCount(buf, "entity rule");
        for (int i = 0; i < entityRuleCount; i++) {
            entityRules.add(new MapState.EntityRule(readString(buf), buf.readBoolean(), readString(buf), readString(buf)));
        }
        return new MapStatePacket(icons, shapes, entityRules, readString(buf),
                buf.readFloat(), buf.readDouble(), buf.readDouble());
    }

    private static void writeString(FriendlyByteBuf buf, String value) {
        buf.writeUtf(value == null ? "" : value, MAX_STRING_LENGTH);
    }

    private static String readString(FriendlyByteBuf buf) {
        return buf.readUtf(MAX_STRING_LENGTH);
    }

    private static int readCount(FriendlyByteBuf buf, String name) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_ENTRIES) {
            throw new IllegalArgumentException("Invalid MapScript " + name + " count: " + count);
        }
        return count;
    }

    public static void handle(MapStatePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        io.github.lyne324.mapscript.MapScript.LOGGER.info("Received MapScript state packet (icons={}, shapes={}, entityRules={})",
                packet.icons.size(), packet.shapes.size(), packet.entityRules.size());
        context.enqueueWork(() -> ClientState.apply(packet));
        context.setPacketHandled(true);
    }
}
