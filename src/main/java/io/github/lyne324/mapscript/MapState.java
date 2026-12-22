package io.github.lyne324.mapscript;

import io.github.lyne324.mapscript.network.MapStatePacket;
import io.github.lyne324.mapscript.network.MapVisibilityPolicy;
import io.github.lyne324.mapscript.network.NetworkHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class MapState {
    private static final Pattern OVERVIEW_MAP_ID_PATTERN = Pattern.compile("[a-z0-9_-]{1,64}");

    public final Map<String, Icon> icons = new LinkedHashMap<>();
    private final Map<String, Long> iconExpirationTicks = new LinkedHashMap<>();
    private final Map<String, Long> shapeExpirationTicks = new LinkedHashMap<>();
    public final Map<String, Shape> shapes = new LinkedHashMap<>();
    public final Map<String, EntityRule> entityRules = new LinkedHashMap<>();
    private final List<Consumer<MinecraftServer>> tickCallbacks = new ArrayList<>();
    private final List<Consumer<MapClickEvent>> mapClickCallbacks = new ArrayList<>();
    private final Map<String, ScriptCallbacks> scriptCallbacks = new LinkedHashMap<>();
    private Map<String, ScriptCallbacks> scriptCallbackSnapshot = Map.of();
    private List<Consumer<MinecraftServer>> tickCallbackSnapshot = List.of();
    private List<Consumer<MapClickEvent>> mapClickCallbackSnapshot = List.of();
    private final Set<UUID> hiddenMinimapPlayers = new HashSet<>();
    public String rotationMode = "north_up";
    public float fixedRotation;
    public double offsetX;
    public double offsetZ;
    public double overviewMinX = -128;
    public double overviewMaxX = 128;
    public double overviewMinZ = -128;
    public double overviewMaxZ = 128;
    public String overviewMapId = "default";
    public boolean overviewBoundsOverridden;
    public MapVisibilityPolicy visibilityPolicy = MapVisibilityPolicy.CLIENT;
    public PlayerMarkerMode playerMarkerMode = PlayerMarkerMode.ALL;
    public String titleJson = "";
    private final Map<UUID, RotationSetting> rotationOverrides = new LinkedHashMap<>();
    private final Map<UUID, String> titleOverrides = new LinkedHashMap<>();

    public record RotationSetting(String mode, float fixedRotation) {}
    private boolean dirty = true;

    public static boolean isValidOverviewMapId(String mapId) {
        return mapId != null && OVERVIEW_MAP_ID_PATTERN.matcher(mapId).matches();
    }

    public void markDirty() {
        dirty = true;
    }

    public void addTickCallback(Consumer<MinecraftServer> callback) {
        tickCallbacks.add(callback);
        tickCallbackSnapshot = List.copyOf(tickCallbacks);
    }

    public void runCallbacks(MinecraftServer server) {
        for (Consumer<MinecraftServer> callback : tickCallbackSnapshot) {
            callback.accept(server);
        }
        for (ScriptCallbacks callbacks : scriptCallbackSnapshot.values()) {
            callbacks.runTickCallbacks(server);
        }
    }

    public void addMapClickCallback(Consumer<MapClickEvent> callback) {
        mapClickCallbacks.add(callback);
        mapClickCallbackSnapshot = List.copyOf(mapClickCallbacks);
    }

    public void replaceScriptCallbacks(String scriptId, ScriptCallbacks callbacks) {
        scriptCallbacks.put(scriptId, callbacks);
        scriptCallbackSnapshot = Collections.unmodifiableMap(new LinkedHashMap<>(scriptCallbacks));
    }

    public void clearScriptCallbacks() {
        tickCallbacks.clear();
        mapClickCallbacks.clear();
        scriptCallbacks.clear();
        scriptCallbackSnapshot = Map.of();
        tickCallbackSnapshot = List.of();
        mapClickCallbackSnapshot = List.of();
    }

    public boolean setMinimapVisible(UUID playerId, boolean visible) {
        boolean changed = visible ? hiddenMinimapPlayers.remove(playerId) : hiddenMinimapPlayers.add(playerId);
        if (changed) {
            markDirty();
        }
        return changed;
    }

    public boolean isMinimapVisible(UUID playerId) {
        return !hiddenMinimapPlayers.contains(playerId);
    }

    public void removePlayer(UUID playerId) {
        boolean changed = hiddenMinimapPlayers.remove(playerId);
        changed |= rotationOverrides.remove(playerId) != null;
        changed |= titleOverrides.remove(playerId) != null;
        if (changed) {
            markDirty();
        }
    }

    public void setRotationOverride(UUID playerId, String mode, float fixedRotation) {
        RotationSetting setting = new RotationSetting(mode, fixedRotation);
        if (!setting.equals(rotationOverrides.put(playerId, setting))) {
            markDirty();
        }
    }

    public void clearRotationOverride(UUID playerId) {
        if (rotationOverrides.remove(playerId) != null) {
            markDirty();
        }
    }

    public RotationSetting rotationFor(UUID playerId) {
        RotationSetting override = rotationOverrides.get(playerId);
        return override != null ? override : new RotationSetting(rotationMode, fixedRotation);
    }

    public void setTitleOverride(UUID playerId, String titleJson) {
        if (!titleJson.equals(titleOverrides.put(playerId, titleJson))) {
            markDirty();
        }
    }

    public void clearTitleOverride(UUID playerId) {
        if (titleOverrides.remove(playerId) != null) {
            markDirty();
        }
    }

    public String titleFor(UUID playerId) {
        String override = titleOverrides.get(playerId);
        return override != null ? override : titleJson;
    }

    public enum PlayerMarkerMode { ALL, TEAM, OFF }

    public void setPlayerMarkerMode(PlayerMarkerMode mode) {
        if (playerMarkerMode != mode) {
            playerMarkerMode = mode;
            markDirty();
        }
    }

    public void setPlayerMarkersEnabled(boolean enabled) {
        setPlayerMarkerMode(enabled ? PlayerMarkerMode.ALL : PlayerMarkerMode.OFF);
    }

    public boolean putIcon(Icon icon) {
        iconExpirationTicks.remove(icon.id());
        if (icon.equals(icons.put(icon.id(), icon))) {
            return false;
        }
        markDirty();
        return true;
    }

    public boolean putTimedIcon(Icon icon, long ttlTicks, long currentTick) {
        if (ttlTicks < 1) {
            throw new IllegalArgumentException("Icon TTL must be positive");
        }
        boolean iconChanged = !icon.equals(icons.put(icon.id(), icon));
        iconExpirationTicks.put(icon.id(), currentTick + ttlTicks);
        if (iconChanged) {
            markDirty();
        }
        return iconChanged;
    }

    public boolean removeIcon(String id) {
        iconExpirationTicks.remove(id);
        if (icons.remove(id) == null) {
            return false;
        }
        markDirty();
        return true;
    }

    public int expireTimedIcons(long currentTick) {
        int expiredCount = 0;
        Iterator<Map.Entry<String, Long>> iterator = iconExpirationTicks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (currentTick >= entry.getValue()) {
                icons.remove(entry.getKey());
                iterator.remove();
                expiredCount++;
            }
        }
        if (expiredCount > 0) {
            markDirty();
        }
        return expiredCount;
    }

    public boolean putShape(Shape shape) {
        shapeExpirationTicks.remove(shape.id());
        if (shape.equals(shapes.put(shape.id(), shape))) {
            return false;
        }
        markDirty();
        return true;
    }

    public boolean putTimedShape(Shape shape, long ttlTicks, long currentTick) {
        if (ttlTicks < 1) {
            throw new IllegalArgumentException("Shape TTL must be positive");
        }
        boolean shapeChanged = !shape.equals(shapes.put(shape.id(), shape));
        shapeExpirationTicks.put(shape.id(), currentTick + ttlTicks);
        if (shapeChanged) {
            markDirty();
        }
        return shapeChanged;
    }

    public boolean removeShape(String id) {
        shapeExpirationTicks.remove(id);
        if (shapes.remove(id) == null) {
            return false;
        }
        markDirty();
        return true;
    }

    public int expireTimedShapes(long currentTick) {
        int expiredCount = 0;
        Iterator<Map.Entry<String, Long>> iterator = shapeExpirationTicks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (currentTick >= entry.getValue()) {
                shapes.remove(entry.getKey());
                iterator.remove();
                expiredCount++;
            }
        }
        if (expiredCount > 0) {
            markDirty();
        }
        return expiredCount;
    }

    public void reset() {
        icons.clear();
        iconExpirationTicks.clear();
        shapeExpirationTicks.clear();
        shapes.clear();
        entityRules.clear();
        hiddenMinimapPlayers.clear();
        clearScriptCallbacks();
        rotationMode = "north_up";
        fixedRotation = 0;
        offsetX = 0;
        offsetZ = 0;
        overviewMinX = -128;
        overviewMaxX = 128;
        overviewMinZ = -128;
        overviewMaxZ = 128;
        overviewMapId = "default";
        overviewBoundsOverridden = false;
        visibilityPolicy = MapVisibilityPolicy.CLIENT;
        playerMarkerMode = PlayerMarkerMode.ALL;
        titleJson = "";
        rotationOverrides.clear();
        titleOverrides.clear();
        markDirty();
    }

    public void dispatchMapClick(MapClickEvent event) {
        for (Consumer<MapClickEvent> callback : mapClickCallbackSnapshot) {
            callback.accept(event);
        }
        for (ScriptCallbacks callbacks : scriptCallbackSnapshot.values()) {
            for (Consumer<MapClickEvent> callback : callbacks.mapClickCallbacks) {
                callback.accept(event);
            }
        }
    }

    public void dispatchMapHover(MapHoverEvent event) {
        for (ScriptCallbacks callbacks : scriptCallbackSnapshot.values()) {
            for (Consumer<MapHoverEvent> callback : callbacks.mapHoverCallbacks) {
                callback.accept(event);
            }
        }
    }

    public void dispatchGameEvent(GameEvent event) {
        for (ScriptCallbacks callbacks : scriptCallbackSnapshot.values()) {
            for (Consumer<GameEvent> callback : callbacks.gameEventCallbacks
                    .getOrDefault(event.type(), List.of())) {
                callback.accept(event);
            }
        }
    }

    public void sync(MinecraftServer server) {
        if (!dirty) {
            return;
        }
        syncNow(server);
    }

    public void syncNow(MinecraftServer server) {
        MapScript.LOGGER.debug("Synchronizing MapScript state (icons={}, shapes={}, entityRules={}, players={})",
                icons.size(), shapes.size(), entityRules.size(), server.getPlayerList().getPlayerCount());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            NetworkHandler.sendToPlayer(player, MapStatePacket.from(this, player));
        }
        dirty = false;
    }

    public boolean visibleTo(Icon icon, ServerPlayer player) {
        return scopeMatches(icon.visibleTo, player);
    }

    public boolean scopeMatches(String scope, ServerPlayer player) {
        PlayerTeam team = player.getScoreboard().getPlayersTeam(player.getGameProfile().getName());
        return scopeMatches(scope, player.getUUID(), player.getGameProfile().getName(),
                team == null ? null : team.getName());
    }

    public boolean scopeMatches(String scope, UUID playerId, String playerName, String teamName) {
        if (scope == null || scope.isBlank() || scope.equals("all")) {
            return true;
        }
        if (scope.startsWith("player:")) {
            String target = scope.substring("player:".length());
            return target.equals(playerId.toString()) || target.equals(playerName);
        }
        if (scope.startsWith("team:")) {
            return teamName != null && teamName.equals(scope.substring("team:".length()));
        }
        return false;
    }

    public List<Icon> visibleIconsFor(UUID playerId, String playerName, String teamName) {
        return icons.values().stream()
                .filter(icon -> scopeMatches(icon.visibleTo(), playerId, playerName, teamName))
                .toList();
    }

    public List<Shape> visibleShapesFor(UUID playerId, String playerName, String teamName) {
        return shapes.values().stream()
                .filter(shape -> scopeMatches(shape.visibleTo(), playerId, playerName, teamName))
                .toList();
    }

    public List<EntityRule> visibleEntityRulesFor(UUID playerId, String playerName, String teamName) {
        return entityRules.values().stream()
                .filter(rule -> scopeMatches(rule.visibleTo(), playerId, playerName, teamName))
                .toList();
    }

    public record Icon(String id, double x, double z, String iconKey, float scale, float rotation,
                       String visibleTo, String texture, int color, float alpha) {
        public Icon(String id, double x, double z, String iconKey, float scale, float rotation, String visibleTo) {
            this(id, x, z, iconKey, scale, rotation, visibleTo, "", -1, 1.0f);
        }
    }
    public record Shape(String id, String type, List<Point> points, int color, float fillAlpha,
                        float lineAlpha, float lineWidth, String visibleTo) {
        public Shape(String id, String type, List<Point> points, int color, float fillAlpha,
                     float lineWidth, String visibleTo) {
            this(id, type, points, color, fillAlpha, fillAlpha, lineWidth, visibleTo);
        }
    }
    public record Point(double x, double z) {}
    public record EntityRule(String target, boolean visible, String overrideIconKey, String visibleTo) {}
    public record OverviewBounds(double minX, double maxX, double minZ, double maxZ) {}
    public record MapClickEvent(double x, double z, int button, String playerName, UUID playerUuid,
                                String playerTeam, boolean expanded) {}
    public record MapHoverEvent(double x, double z, String playerName, UUID playerUuid,
                                String playerTeam, boolean expanded) {}
    public record GameEvent(String type, String playerName, UUID playerUuid, String playerTeam,
                            String dimension, double x, double y, double z,
                            String fromDimension, String toDimension) {}

    public static String teamNameOf(ServerPlayer player) {
        PlayerTeam team = player.getScoreboard().getPlayersTeam(player.getGameProfile().getName());
        return team == null ? "" : team.getName();
    }

    public static final class ScriptCallbacks {
        private final List<Consumer<MinecraftServer>> tickCallbacks = new ArrayList<>();
        private final List<Consumer<MapClickEvent>> mapClickCallbacks = new ArrayList<>();
        private final List<Consumer<MapHoverEvent>> mapHoverCallbacks = new ArrayList<>();
        private final Map<String, List<Consumer<GameEvent>>> gameEventCallbacks = new LinkedHashMap<>();

        public void addTickCallback(Consumer<MinecraftServer> callback) {
            tickCallbacks.add(callback);
        }

        public void addMapClickCallback(Consumer<MapClickEvent> callback) {
            mapClickCallbacks.add(callback);
        }

        public void addMapHoverCallback(Consumer<MapHoverEvent> callback) {
            mapHoverCallbacks.add(callback);
        }

        public void addGameEventCallback(String type, Consumer<GameEvent> callback) {
            gameEventCallbacks.computeIfAbsent(type, ignored -> new ArrayList<>()).add(callback);
        }

        private void runTickCallbacks(MinecraftServer server) {
            for (Consumer<MinecraftServer> callback : tickCallbacks) {
                callback.accept(server);
            }
        }
    }
}
