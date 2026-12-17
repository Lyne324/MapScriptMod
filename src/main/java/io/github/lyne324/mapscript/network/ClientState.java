package io.github.lyne324.mapscript.network;

import io.github.lyne324.mapscript.MapState;
import io.github.lyne324.mapscript.MapScript;

import java.util.List;

public final class ClientState {
    public static List<MapState.Icon> icons = List.of();
    public static List<MapState.Shape> shapes = List.of();
    public static List<MapState.EntityRule> entityRules = List.of();
    public static String rotationMode = "north_up";
    public static float fixedRotation;
    public static double offsetX;
    public static double offsetZ;
    public static double overviewMinX = -128;
    public static double overviewMaxX = 128;
    public static double overviewMinZ = -128;
    public static double overviewMaxZ = 128;
    public static String overviewMapId = "default";
    public static boolean overviewBoundsOverridden;
    public static MapVisibilityPolicy visibilityPolicy = MapVisibilityPolicy.CLIENT;
    public static boolean minimapVisible = true;
    public static MapState.PlayerMarkerMode playerMarkerMode = MapState.PlayerMarkerMode.ALL;
    public static String titleJson = "";

    private ClientState() {}

    public static void apply(MapStatePacket packet) {
        icons = packet.icons;
        shapes = packet.shapes;
        entityRules = packet.entityRules;
        rotationMode = packet.rotationMode;
        fixedRotation = packet.fixedRotation;
        offsetX = packet.offsetX;
        offsetZ = packet.offsetZ;
        overviewMinX = packet.overviewMinX;
        overviewMaxX = packet.overviewMaxX;
        overviewMinZ = packet.overviewMinZ;
        overviewMaxZ = packet.overviewMaxZ;
        overviewMapId = packet.overviewMapId;
        overviewBoundsOverridden = packet.overviewBoundsOverridden;
        visibilityPolicy = packet.visibilityPolicy;
        minimapVisible = packet.minimapVisible;
        playerMarkerMode = packet.playerMarkerMode;
        titleJson = packet.titleJson;
        MapScript.LOGGER.debug("Applied MapScript client state (icons={}, shapes={}, entityRules={})",
                icons.size(), shapes.size(), entityRules.size());
    }
}
