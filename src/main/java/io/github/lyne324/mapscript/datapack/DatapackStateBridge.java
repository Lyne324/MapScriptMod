package io.github.lyne324.mapscript.datapack;

import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

public final class DatapackStateBridge {
    public static final ResourceLocation STORAGE_ID = new ResourceLocation(MapScript.MOD_ID, "bridge");
    private static final String VERSION_KEY = "version";
    private static final String EVENTS_KEY = "events";
    private static final int STORAGE_VERSION = 1;
    private static final int MAX_EVENTS_PER_TICK = 64;
    private static final int MAX_PENDING_EVENTS = 256;
    private static final int MAX_SHAPE_POINTS = 128;
    private static final int MAX_STRING_LENGTH = 128;
    private static final double MAX_COORDINATE = 30_000_000.0;
    private static final Pattern ID_PATTERN = Pattern.compile("[a-zA-Z0-9._:-]{1,128}");

    private DatapackStateBridge() {}

    public static void process(MinecraftServer server) {
        CompoundTag storage = server.getCommandStorage().get(STORAGE_ID);
        if (!storage.contains(EVENTS_KEY)) {
            return;
        }
        if (!storage.contains(VERSION_KEY, Tag.TAG_INT)
                || storage.getInt(VERSION_KEY) != STORAGE_VERSION) {
            storage.remove(EVENTS_KEY);
            server.getCommandStorage().set(STORAGE_ID, storage);
            MapScript.LOGGER.warn("Discarded malformed MapScript datapack bridge queue: expected version {}",
                    STORAGE_VERSION);
            return;
        }
        if (!storage.contains(EVENTS_KEY, Tag.TAG_LIST)) {
            storage.remove(EVENTS_KEY);
            server.getCommandStorage().set(STORAGE_ID, storage);
            MapScript.LOGGER.warn("Discarded malformed MapScript datapack bridge queue: expected a list");
            return;
        }

        Tag rawEvents = storage.get(EVENTS_KEY);
        if (!(rawEvents instanceof ListTag events)
                || (events.size() > 0 && events.getElementType() != Tag.TAG_COMPOUND)) {
            storage.remove(EVENTS_KEY);
            server.getCommandStorage().set(STORAGE_ID, storage);
            MapScript.LOGGER.warn("Discarded malformed MapScript datapack bridge queue: expected compound events");
            return;
        }
        if (events.isEmpty()) {
            storage.remove(EVENTS_KEY);
            server.getCommandStorage().set(STORAGE_ID, storage);
            return;
        }

        int processCount = Math.min(events.size(), MAX_EVENTS_PER_TICK);
        int invalidCount = 0;
        String firstError = null;
        for (int i = 0; i < processCount; i++) {
            try {
                applyEvent(MapScript.STATE, server, events.getCompound(i));
            } catch (IllegalArgumentException error) {
                invalidCount++;
                if (firstError == null) {
                    firstError = error.getMessage();
                }
            }
        }

        int remainingCount = Math.min(events.size() - processCount, MAX_PENDING_EVENTS);
        if (remainingCount == 0) {
            storage.remove(EVENTS_KEY);
        } else {
            ListTag remaining = new ListTag();
            for (int i = processCount; i < processCount + remainingCount; i++) {
                remaining.add(events.get(i).copy());
            }
            storage.put(EVENTS_KEY, remaining);
        }
        server.getCommandStorage().set(STORAGE_ID, storage);

        int droppedCount = events.size() - processCount - remainingCount;
        if (invalidCount > 0 || droppedCount > 0) {
            MapScript.LOGGER.warn("Processed MapScript datapack bridge queue (invalid={}, dropped={}, firstError={})",
                    invalidCount, droppedCount, firstError);
        }
    }

    static void applyEvent(MapState state, MinecraftServer server, CompoundTag event) {
        String operation = requiredString(event, "op", 32);
        switch (operation) {
            case "icon_set" -> {
                String id = requiredId(event, "id");
                double x = coordinate(event, "x");
                double z = coordinate(event, "z");
                String key = optionalString(event, "key", "marker", 64);
                float scale = (float) boundedNumber(event, "scale", 1.0, 0.01, 8.0);
                float rotation = (float) boundedNumber(event, "rotation", 0.0, -36000.0, 36000.0);
                float alpha = (float) boundedNumber(event, "alpha", 1.0, 0.0, 1.0);
                double colorValue = boundedNumber(event, "color", -1, -1, 0xFFFFFF);
                if (colorValue != Math.rint(colorValue)) {
                    throw new IllegalArgumentException("Icon color must be an integer");
                }
                String texture = optionalString(event, "texture", "", 256);
                if (!texture.isEmpty() && (!texture.contains(":")
                        || ResourceLocation.tryParse(texture) == null)) {
                    throw new IllegalArgumentException("Invalid icon texture resource location");
                }
                String audience = audience(event);
                MapState.Icon icon = new MapState.Icon(id, x, z, key, scale, rotation,
                        audience, texture, (int) colorValue, alpha);
                if (event.contains("ttlTicks")) {
                    if (server == null) {
                        throw new IllegalArgumentException("Timed icon events require a server tick");
                    }
                    double ttl = boundedNumber(event, "ttlTicks", Double.NaN, 1, 72000);
                    if (ttl != Math.rint(ttl)) {
                        throw new IllegalArgumentException("Icon ttlTicks must be an integer");
                    }
                    state.putTimedIcon(icon, (long) ttl, server.getTickCount());
                } else {
                    state.putIcon(icon);
                }
            }
            case "icon_remove" -> state.removeIcon(requiredId(event, "id"));
            case "shape_set" -> {
                String id = requiredId(event, "id");
                String type = requiredString(event, "type", 32);
                List<MapState.Point> points = readPoints(event);
                double colorValue = boundedNumber(event, "color", 0xFFFFFF, 0, 0xFFFFFF);
                if (colorValue != Math.rint(colorValue)) {
                    throw new IllegalArgumentException("Shape color must be an integer");
                }
                int color = (int) colorValue;
                float alpha = (float) boundedNumber(event, "fillAlpha", 0.3, 0.0, 1.0);
                float lineAlpha = (float) boundedNumber(event, "lineAlpha", alpha, 0.0, 1.0);
                float lineWidth = (float) boundedNumber(event, "lineWidth", 2.0, 0.1, 32.0);
                MapState.Shape shape = new MapState.Shape(id, type, points, color, alpha, lineAlpha,
                        lineWidth, audience(event));
                if (event.contains("ttlTicks")) {
                    if (server == null) {
                        throw new IllegalArgumentException("Timed shape events require a server tick");
                    }
                    double ttl = boundedNumber(event, "ttlTicks", Double.NaN, 1, 72000);
                    if (ttl != Math.rint(ttl)) {
                        throw new IllegalArgumentException("Shape ttlTicks must be an integer");
                    }
                    state.putTimedShape(shape, (long) ttl, server.getTickCount());
                } else {
                    state.putShape(shape);
                }
            }
            case "shape_remove" -> state.removeShape(requiredId(event, "id"));
            case "player_visibility" -> {
                UUID playerId = resolvePlayerId(server, event);
                boolean visible = requiredBoolean(event, "visible");
                state.setMinimapVisible(playerId, visible);
            }
            case "player_tracking" -> {
                if (event.contains("mode", Tag.TAG_STRING)) {
                    switch (event.getString("mode")) {
                        case "all" -> state.setPlayerMarkerMode(MapState.PlayerMarkerMode.ALL);
                        case "team" -> state.setPlayerMarkerMode(MapState.PlayerMarkerMode.TEAM);
                        case "off" -> state.setPlayerMarkerMode(MapState.PlayerMarkerMode.OFF);
                        default -> throw new IllegalArgumentException(
                                "player_tracking mode must be all, team, or off");
                    }
                } else {
                    state.setPlayerMarkersEnabled(requiredBoolean(event, "enabled"));
                }
            }
            default -> throw new IllegalArgumentException("Unknown bridge operation: " + operation);
        }
    }

    private static List<MapState.Point> readPoints(CompoundTag event) {
        if (!event.contains("points", Tag.TAG_LIST)) {
            throw new IllegalArgumentException("shape_set requires a points list");
        }
        ListTag pointsTag = event.getList("points", Tag.TAG_COMPOUND);
        if (pointsTag.size() < 2 || pointsTag.size() > MAX_SHAPE_POINTS) {
            throw new IllegalArgumentException("Shape point count must be between 2 and " + MAX_SHAPE_POINTS);
        }
        List<MapState.Point> points = new ArrayList<>(pointsTag.size());
        for (int i = 0; i < pointsTag.size(); i++) {
            CompoundTag point = pointsTag.getCompound(i);
            points.add(new MapState.Point(coordinate(point, "x"), coordinate(point, "z")));
        }
        return List.copyOf(points);
    }

    private static UUID resolvePlayerId(MinecraftServer server, CompoundTag event) {
        String player = requiredString(event, "player", MAX_STRING_LENGTH);
        try {
            return UUID.fromString(player);
        } catch (IllegalArgumentException ignored) {
            ServerPlayer onlinePlayer = server == null ? null : server.getPlayerList().getPlayerByName(player);
            if (onlinePlayer == null) {
                throw new IllegalArgumentException("Unknown online player or UUID: " + player);
            }
            return onlinePlayer.getUUID();
        }
    }

    private static String requiredId(CompoundTag event, String key) {
        String id = requiredString(event, key, MAX_STRING_LENGTH);
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid marker id: " + id);
        }
        return id;
    }

    private static String audience(CompoundTag event) {
        String audience = optionalString(event, "visibleTo", "all", MAX_STRING_LENGTH);
        if (audience.isBlank() || audience.equals("all")
                || audience.startsWith("team:") && audience.length() > 5
                || audience.startsWith("player:") && audience.length() > 7) {
            return audience.isBlank() ? "all" : audience;
        }
        throw new IllegalArgumentException("Invalid marker visibleTo audience: " + audience);
    }

    private static String requiredString(CompoundTag event, String key, int maxLength) {
        if (!event.contains(key, Tag.TAG_STRING)) {
            throw new IllegalArgumentException("Missing string field: " + key);
        }
        String value = event.getString(key);
        if (value.isBlank() || value.length() > maxLength || containsControlCharacter(value)) {
            throw new IllegalArgumentException("Invalid string field: " + key);
        }
        return value;
    }

    private static String optionalString(CompoundTag event, String key, String fallback, int maxLength) {
        if (!event.contains(key)) {
            return fallback;
        }
        return requiredString(event, key, maxLength);
    }

    private static boolean requiredBoolean(CompoundTag event, String key) {
        if (!event.contains(key, Tag.TAG_BYTE)) {
            throw new IllegalArgumentException("Missing boolean field: " + key);
        }
        return event.getBoolean(key);
    }

    private static double coordinate(CompoundTag event, String key) {
        return boundedNumber(event, key, Double.NaN, -MAX_COORDINATE, MAX_COORDINATE);
    }

    private static double boundedNumber(CompoundTag event, String key, double fallback,
                                        double min, double max) {
        if (!event.contains(key)) {
            if (Double.isNaN(fallback)) {
                throw new IllegalArgumentException("Missing numeric field: " + key);
            }
            return fallback;
        }
        Tag tag = event.get(key);
        if (!(tag instanceof NumericTag numeric)) {
            throw new IllegalArgumentException("Expected numeric field: " + key);
        }
        double value = numeric.getAsDouble();
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException("Numeric field out of range: " + key);
        }
        return value;
    }

    private static boolean containsControlCharacter(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
