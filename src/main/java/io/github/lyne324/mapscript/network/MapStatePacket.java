package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class MapStatePacket {
    static final int FORMAT_VERSION = 9;
    private static final int MAX_STRING_LENGTH = 256;
    private static final int MAX_TITLE_LENGTH = 4096;
    static final int MAX_ENTRIES = 4096;
    private static final int MAX_POINTS = 1024;
    public final List<MapState.Icon> icons;
    public final List<MapState.Shape> shapes;
    public final List<MapState.EntityRule> entityRules;
    public final String rotationMode;
    public final float fixedRotation;
    public final double offsetX;
    public final double offsetZ;
    public final double overviewMinX;
    public final double overviewMaxX;
    public final double overviewMinZ;
    public final double overviewMaxZ;
    public final String overviewMapId;
    public final boolean overviewBoundsOverridden;
    public final MapVisibilityPolicy visibilityPolicy;
    public final boolean minimapVisible;
    public final MapState.PlayerMarkerMode playerMarkerMode;
    public final String titleJson;

    MapStatePacket(List<MapState.Icon> icons, List<MapState.Shape> shapes, List<MapState.EntityRule> entityRules,
                   String rotationMode,
                   float fixedRotation, double offsetX, double offsetZ,
                   double overviewMinX, double overviewMaxX,
                   double overviewMinZ, double overviewMaxZ,
                   String overviewMapId, boolean overviewBoundsOverridden,
                   MapVisibilityPolicy visibilityPolicy, boolean minimapVisible,
                   MapState.PlayerMarkerMode playerMarkerMode, String titleJson) {
        this.icons = icons;
        this.shapes = shapes;
        this.entityRules = entityRules;
        this.rotationMode = rotationMode;
        this.fixedRotation = fixedRotation;
        this.offsetX = offsetX;
        this.offsetZ = offsetZ;
        this.overviewMinX = overviewMinX;
        this.overviewMaxX = overviewMaxX;
        this.overviewMinZ = overviewMinZ;
        this.overviewMaxZ = overviewMaxZ;
        this.overviewMapId = overviewMapId;
        this.overviewBoundsOverridden = overviewBoundsOverridden;
        this.visibilityPolicy = visibilityPolicy;
        this.minimapVisible = minimapVisible;
        this.playerMarkerMode = playerMarkerMode;
        this.titleJson = titleJson == null ? "" : titleJson;
    }

    public static MapStatePacket from(MapState state, net.minecraft.server.level.ServerPlayer player) {
        net.minecraft.world.scores.PlayerTeam team =
                player.getScoreboard().getPlayersTeam(player.getGameProfile().getName());
        String teamName = team == null ? null : team.getName();
        return from(state, player.getUUID(), player.getGameProfile().getName(), teamName);
    }

    static MapStatePacket from(MapState state, java.util.UUID playerId, String playerName, String teamName) {
        List<MapState.Icon> icons = state.visibleIconsFor(
                playerId, playerName, teamName);
        List<MapState.Shape> shapes = state.visibleShapesFor(
                playerId, playerName, teamName);
        List<MapState.EntityRule> entityRules = state.visibleEntityRulesFor(
                playerId, playerName, teamName);
        MapScript.LOGGER.debug("Building MapScript packet for {} (icons={}, shapes={}, entityRules={})",
                playerName, icons.size(), shapes.size(), entityRules.size());
        return new MapStatePacket(
                icons,
                shapes,
                entityRules,
                state.rotationFor(playerId).mode(), state.rotationFor(playerId).fixedRotation(),
                state.offsetX, state.offsetZ,
                state.overviewMinX, state.overviewMaxX, state.overviewMinZ, state.overviewMaxZ,
                state.overviewMapId, state.overviewBoundsOverridden, state.visibilityPolicy,
                state.isMinimapVisible(playerId), state.playerMarkerMode, state.titleFor(playerId)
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
            writeString(buf, icon.texture());
            buf.writeInt(icon.color());
            buf.writeFloat(icon.alpha());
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
            buf.writeFloat(shape.lineAlpha());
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
        buf.writeDouble(packet.overviewMinX);
        buf.writeDouble(packet.overviewMaxX);
        buf.writeDouble(packet.overviewMinZ);
        buf.writeDouble(packet.overviewMaxZ);
        writeString(buf, packet.overviewMapId);
        buf.writeBoolean(packet.overviewBoundsOverridden);
        buf.writeVarInt(packet.visibilityPolicy.ordinal());
        buf.writeBoolean(packet.minimapVisible);
        buf.writeVarInt(packet.playerMarkerMode.ordinal());
        buf.writeUtf(packet.titleJson, MAX_TITLE_LENGTH);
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
            String texture = readString(buf);
            int color = buf.readInt();
            float alpha = buf.readFloat();
            if (!Double.isFinite(x) || !Double.isFinite(z) || Math.abs(x) > 30_000_000.0
                    || Math.abs(z) > 30_000_000.0 || !Float.isFinite(scale) || scale < 0.01f || scale > 8.0f
                    || !Float.isFinite(rotation) || Math.abs(rotation) > 36_000.0f
                    || !Float.isFinite(alpha) || alpha < 0.0f || alpha > 1.0f
                    || color < -1 || color > 0xFFFFFF
                    || !texture.isEmpty() && (!texture.contains(":") || ResourceLocation.tryParse(texture) == null)) {
                throw new IllegalArgumentException("Invalid MapScript icon attributes");
            }
            icons.add(new MapState.Icon(id, x, z, iconKey, scale, rotation, visibleTo,
                    texture, color, alpha));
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
            float lineAlpha = buf.readFloat();
            float lineWidth = buf.readFloat();
            shapes.add(new MapState.Shape(id, type, points, color, fillAlpha, lineAlpha, lineWidth, readString(buf)));
        }
        List<MapState.EntityRule> entityRules = new ArrayList<>();
        int entityRuleCount = readCount(buf, "entity rule");
        for (int i = 0; i < entityRuleCount; i++) {
            entityRules.add(new MapState.EntityRule(readString(buf), buf.readBoolean(), readString(buf), readString(buf)));
        }
        String rotationMode = readString(buf);
        float fixedRotation = buf.readFloat();
        double offsetX = buf.readDouble();
        double offsetZ = buf.readDouble();
        double overviewMinX = buf.readDouble();
        double overviewMaxX = buf.readDouble();
        double overviewMinZ = buf.readDouble();
        double overviewMaxZ = buf.readDouble();
        String overviewMapId = readString(buf);
        boolean overviewBoundsOverridden = buf.readBoolean();
        int visibilityPolicyId = buf.readVarInt();
        MapVisibilityPolicy[] visibilityPolicies = MapVisibilityPolicy.values();
        if (visibilityPolicyId < 0 || visibilityPolicyId >= visibilityPolicies.length) {
            throw new IllegalArgumentException("Invalid MapScript visibility policy: " + visibilityPolicyId);
        }
        boolean minimapVisible = buf.readBoolean();
        int playerMarkerModeId = buf.readVarInt();
        MapState.PlayerMarkerMode[] playerMarkerModes = MapState.PlayerMarkerMode.values();
        if (playerMarkerModeId < 0 || playerMarkerModeId >= playerMarkerModes.length) {
            throw new IllegalArgumentException("Invalid MapScript player marker mode: " + playerMarkerModeId);
        }
        String titleJson = buf.readUtf(MAX_TITLE_LENGTH);
        MapStatePacket packet = new MapStatePacket(icons, shapes, entityRules, rotationMode,
                fixedRotation, offsetX, offsetZ,
                overviewMinX, overviewMaxX, overviewMinZ, overviewMaxZ,
                overviewMapId, overviewBoundsOverridden, visibilityPolicies[visibilityPolicyId],
                minimapVisible, playerMarkerModes[playerMarkerModeId], titleJson);
        if (!MapState.isValidOverviewMapId(packet.overviewMapId)) {
            throw new IllegalArgumentException("Invalid MapScript overview map id: " + packet.overviewMapId);
        }
        return packet;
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
        io.github.lyne324.mapscript.MapScript.LOGGER.debug("Received MapScript state packet (icons={}, shapes={}, entityRules={})",
                packet.icons.size(), packet.shapes.size(), packet.entityRules.size());
        context.enqueueWork(() -> ClientState.apply(packet));
        context.setPacketHandled(true);
    }
}
