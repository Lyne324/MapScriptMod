package io.github.lyne324.mapscript.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class OverviewMapRenderer {
    private static Metadata metadata;
    private static String cachedMapId;
    private static String lastLoadAttemptMapId;
    private static long nextLoadAttemptMillis;

    private OverviewMapRenderer() {}

    public static void clearCache() {
        metadata = null;
        cachedMapId = null;
        lastLoadAttemptMapId = null;
        nextLoadAttemptMillis = 0;
    }

    public static boolean render(GuiGraphics graphics, int left, int top, int size,
                                 double centerX, double centerZ, float rotation,
                                 double worldUnitsPerPixel, String mapId, boolean boundsOverridden,
                                 double overrideMinX, double overrideMaxX,
                                 double overrideMinZ, double overrideMaxZ) {
        Metadata map = metadata(mapId);
        if (map == null) {
            return false;
        }
        double minX = boundsOverridden ? overrideMinX : map.minX;
        double maxX = boundsOverridden ? overrideMaxX : map.maxX;
        double minZ = boundsOverridden ? overrideMinZ : map.minZ;
        double maxZ = boundsOverridden ? overrideMaxZ : map.maxZ;
        double pixelsPerWorldUnit = 1.0 / worldUnitsPerPixel;
        double imageWidth = (maxX - minX) * pixelsPerWorldUnit;
        double imageHeight = (maxZ - minZ) * pixelsPerWorldUnit;
        double mapCenterX = left + size / 2.0;
        double mapCenterY = top + size / 2.0;
        double worldCenterX = (minX + maxX) / 2.0;
        double worldCenterZ = (minZ + maxZ) / 2.0;
        double imageCenterX = mapCenterX + (worldCenterX - centerX) * pixelsPerWorldUnit;
        double imageCenterY = mapCenterY + (worldCenterZ - centerZ) * pixelsPerWorldUnit;

        graphics.pose().pushPose();
        graphics.pose().translate(imageCenterX, imageCenterY, 0);
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(rotation));
        graphics.pose().translate(-imageWidth / 2.0, -imageHeight / 2.0, 0);
        graphics.blit(map.texture, 0, 0, (int) Math.ceil(imageWidth), (int) Math.ceil(imageHeight),
                0, 0, map.textureWidth, map.textureHeight, map.textureWidth, map.textureHeight);
        graphics.pose().popPose();
        return true;
    }

    private static Metadata metadata(String mapId) {
        if (metadata != null && mapId.equals(cachedMapId)) {
            return metadata;
        }
        long now = System.currentTimeMillis();
        if (mapId.equals(lastLoadAttemptMapId) && now < nextLoadAttemptMillis) {
            return null;
        }
        cachedMapId = mapId;
        metadata = null;
        lastLoadAttemptMapId = mapId;
        nextLoadAttemptMillis = now + 1000L;
        try {
            if (!MapState.isValidOverviewMapId(mapId)) {
                MapScript.LOGGER.warn("Invalid MapScript overview map id: {}", mapId);
                return null;
            }
            ResourceLocation metadataLocation =
                    new ResourceLocation(MapScript.MOD_ID, "minimap/" + mapId + ".json");
            Minecraft minecraft = Minecraft.getInstance();
            var resource = minecraft.getResourceManager().getResource(metadataLocation).orElse(null);
            if (resource == null) {
                MapScript.LOGGER.info("MapScript overview metadata not found: {}", metadataLocation);
                return null;
            }
            JsonObject json;
            try (InputStreamReader reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            }
            ResourceLocation texture = ResourceLocation.tryParse(json.get("texture").getAsString());
            if (texture == null) {
                throw new IllegalArgumentException("Invalid overview texture resource");
            }
            if (minecraft.getResourceManager().getResource(texture).isEmpty()) {
                MapScript.LOGGER.warn("MapScript overview texture not found: {}", texture);
                return null;
            }
            double minX = json.get("minX").getAsDouble();
            double maxX = json.get("maxX").getAsDouble();
            double minZ = json.get("minZ").getAsDouble();
            double maxZ = json.get("maxZ").getAsDouble();
            int textureWidth = json.get("textureWidth").getAsInt();
            int textureHeight = json.get("textureHeight").getAsInt();
            if (!Double.isFinite(minX) || !Double.isFinite(maxX)
                    || !Double.isFinite(minZ) || !Double.isFinite(maxZ)
                    || maxX <= minX || maxZ <= minZ
                    || textureWidth <= 0 || textureHeight <= 0) {
                throw new IllegalArgumentException("Invalid overview map bounds or texture dimensions");
            }
            metadata = new Metadata(texture, minX, maxX, minZ, maxZ, textureWidth, textureHeight);
            MapScript.LOGGER.info("Loaded MapScript overview map '{}' from {} (texture={}, x=[{}, {}], z=[{}, {}])",
                    mapId, metadataLocation, texture, minX, maxX, minZ, maxZ);
        } catch (Exception error) {
            MapScript.LOGGER.warn("Unable to load MapScript overview map metadata for '{}'", mapId, error);
        }
        return metadata;
    }

    private record Metadata(ResourceLocation texture, double minX, double maxX, double minZ, double maxZ,
                            int textureWidth, int textureHeight) {}
}
