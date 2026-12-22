package io.github.lyne324.mapscript.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.lyne324.mapscript.ClientSetup;
import io.github.lyne324.mapscript.MapState;
import io.github.lyne324.mapscript.network.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import io.github.lyne324.mapscript.network.MapClickPacket;
import io.github.lyne324.mapscript.network.MapHoverPacket;
import io.github.lyne324.mapscript.network.NetworkHandler;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class MinimapOverlay {
    private static final int MARGIN = 8;
    private static final int HANDHELD_BOTTOM_GAP = 4;
    private static final int EXPERIENCE_BAR_HEIGHT = 32;
    private static final int[] DISPLAY_ORIGIN = new int[2];
    private static final double[] SCREEN_POSITION = new double[2];
    private static double[] SHAPE_SCREEN_X = new double[64];
    private static double[] SHAPE_SCREEN_Y = new double[64];
    private static double[] POLYGON_INTERSECTIONS = new double[64];
    private static final int MAX_TEXTURE_CACHE_SIZE = 256;
    private static final Map<String, ResourceLocation> ICON_TEXTURES =
            new LinkedHashMap<>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> eldest) {
                    return size() > MAX_TEXTURE_CACHE_SIZE;
                }
            };
    private static boolean renderedOnce;
    private static String cachedTitleJson = "";
    private static Component cachedTitle;

    private MinimapOverlay() {}

    public static void render(GuiGraphics graphics, float partialTick) {
        if (!ClientSetup.isVisible()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui) {
            return;
        }

        if (!renderedOnce) {
            io.github.lyne324.mapscript.MapScript.LOGGER.info("MapScript overlay rendering (icons={}, shapes={})",
                    ClientState.icons.size(), ClientState.shapes.size());
            renderedOnce = true;
        }
        int size = displaySize(graphics.guiWidth(), graphics.guiHeight());
        displayOrigin(graphics.guiWidth(), graphics.guiHeight(), size, DISPLAY_ORIGIN);
        int left = DISPLAY_ORIGIN[0];
        int top = DISPLAY_ORIGIN[1];
        graphics.fill(left, top, left + size, top + size,
                withOpacity(0x00101010, ClientSettings.BACKGROUND_OPACITY_PERCENT.get()));

        double playerX = interpolatedX(player, partialTick);
        double playerZ = interpolatedZ(player, partialTick);
        double centerX = playerX + ClientState.offsetX;
        double centerZ = playerZ + ClientState.offsetZ;
        float rotation = mapRotation(interpolatedRotation(player, partialTick));
        double worldUnitsPerPixel = 4.0 / ClientSetup.effectiveZoom();
        ScreenTransform transform = new ScreenTransform(left + size / 2.0, top + size / 2.0,
                centerX, centerZ, 1.0 / worldUnitsPerPixel,
                Math.cos(Math.toRadians(rotation)), Math.sin(Math.toRadians(rotation)));
        graphics.enableScissor(left, top, left + size, top + size);
        boolean terrainRendering = ClientSettings.TERRAIN_RENDERING.get();
        boolean ceilingMap = terrainRendering && ClientSettings.CEILING_TRANSPARENCY.get()
                && CeilingMapRenderer.renderIfIndoors(graphics, left, top, size, centerX, centerZ,
                rotation, worldUnitsPerPixel, minecraft.level, player.blockPosition());
        boolean hasOverview = ceilingMap || (ClientSettings.OVERVIEW_MAP_RENDERING.get()
                && OverviewMapRenderer.render(
                graphics, left, top, size, centerX, centerZ,
                rotation, worldUnitsPerPixel, ClientState.overviewMapId, ClientState.overviewBoundsOverridden,
                ClientState.overviewMinX, ClientState.overviewMaxX,
                ClientState.overviewMinZ, ClientState.overviewMaxZ));
        if (!hasOverview) {
            drawGrid(graphics, left, top, size);
        }

        for (MapState.Shape shape : ClientState.shapes) {
            drawShape(graphics, shape, left, top, size, transform);
        }
        for (MapState.Icon icon : ClientState.icons) {
            transform.apply(icon.x(), icon.z(), SCREEN_POSITION);
            double x = SCREEN_POSITION[0];
            double y = SCREEN_POSITION[1];
            double iconSize = Math.min(size, 5.0 * icon.scale());
            if (!intersectsViewport(x, y, iconSize, left, top, size)) {
                continue;
            }
            drawIcon(graphics, icon, x, y, iconSize);
        }
        if (ClientState.playerMarkerMode != MapState.PlayerMarkerMode.OFF) {
            for (Player other : minecraft.level.players()) {
                if (other == player) {
                    continue;
                }
                if (ClientState.playerMarkerMode == MapState.PlayerMarkerMode.TEAM
                        && (player.getTeam() == null || other.getTeam() == null
                        || !player.getTeam().getName().equals(other.getTeam().getName()))) {
                    continue;
                }
                MapState.EntityRule rule = ruleFor(other);
                if (rule != null && !rule.visible()) {
                    continue;
                }
                double worldX = interpolatedX(other, partialTick);
                double worldZ = interpolatedZ(other, partialTick);
                transform.apply(worldX, worldZ, SCREEN_POSITION);
                double x = SCREEN_POSITION[0];
                double y = SCREEN_POSITION[1];
                int markerSize = playerMarkerSize();
                if (!intersectsViewport(x, y, markerSize, left, top, size)) {
                    continue;
                }
                if (ClientSettings.PLAYER_FACE_ICONS.get()
                        && drawPlayerFace(graphics, minecraft, other, x, y, markerSize)) {
                    continue;
                }
                double half = markerSize / 2.0;
                fillAt(graphics, x - half, y - half, x + half, y + half,
                        iconColor(rule == null || rule.overrideIconKey().isBlank()
                                ? "ally" : rule.overrideIconKey()));
            }
        }
        transform.apply(playerX, playerZ, SCREEN_POSITION);
        double playerScreenX = SCREEN_POSITION[0];
        double playerScreenY = SCREEN_POSITION[1];
        int selfMarkerSize = selfMarkerSize();
        if (intersectsViewport(playerScreenX, playerScreenY, selfMarkerSize, left, top, size)) {
            double half = selfMarkerSize / 2.0;
            fillAt(graphics, playerScreenX - half, playerScreenY - half,
                    playerScreenX + half, playerScreenY + half, 0xFF55FF55);
        }
        drawBorder(graphics, left, top, size);
        graphics.disableScissor();
        Component customTitle = customTitle();
        Component title = customTitle != null ? customTitle
                : ClientSetup.isHandheldMode()
                ? Component.translatable("overlay.mapscript.handheld")
                : ClientSetup.isExpanded()
                ? Component.translatable("overlay.mapscript.expanded")
                : Component.literal("MapScript");
        if (ceilingMap) {
            title = title.copy().append("  [indoor]");
        }
        graphics.drawString(minecraft.font, title, left + 5, top + 5, 0xFFFFFFFF, true);
        if (ClientSetup.isExpanded()) {
            graphics.drawString(minecraft.font, net.minecraft.network.chat.Component.translatable(
                            "overlay.mapscript.zoom_controls",
                            String.format(Locale.ROOT, "%.1f", ClientSetup.zoom),
                            ClientSetup.zoomResetKey.getTranslatedKeyMessage().getString()),
                    left + 5, top + 17, 0xFFFFFFFF, true);
        }
    }

    private static double lastHoverX = Double.NaN;
    private static double lastHoverZ = Double.NaN;
    private static boolean lastHoverExpanded;

    public static boolean handleClick(double mouseX, double mouseY, int button, int guiWidth, int guiHeight) {
        double[] world = mouseToWorld(mouseX, mouseY, guiWidth, guiHeight);
        if (world == null) {
            return false;
        }
        NetworkHandler.CHANNEL.sendToServer(new MapClickPacket(world[0], world[1], button,
                ClientSetup.isExpanded()));
        return true;
    }

    public static void sendHover(double mouseX, double mouseY, int guiWidth, int guiHeight) {
        double[] world = mouseToWorld(mouseX, mouseY, guiWidth, guiHeight);
        if (world == null) {
            lastHoverX = Double.NaN;
            lastHoverZ = Double.NaN;
            return;
        }
        boolean expanded = ClientSetup.isExpanded();
        if (world[0] == lastHoverX && world[1] == lastHoverZ && expanded == lastHoverExpanded) {
            return;
        }
        lastHoverX = world[0];
        lastHoverZ = world[1];
        lastHoverExpanded = expanded;
        NetworkHandler.CHANNEL.sendToServer(new MapHoverPacket(world[0], world[1], expanded));
    }

    private static double[] mouseToWorld(double mouseX, double mouseY, int guiWidth, int guiHeight) {
        if (!ClientSetup.isVisible() || (!ClientSetup.isExpanded() && !ClientSetup.isHandheldMode())) {
            return null;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return null;
        }
        int size = displaySize(guiWidth, guiHeight);
        displayOrigin(guiWidth, guiHeight, size, DISPLAY_ORIGIN);
        int left = DISPLAY_ORIGIN[0];
        int top = DISPLAY_ORIGIN[1];
        if (mouseX < left || mouseX >= left + size || mouseY < top || mouseY >= top + size) {
            return null;
        }
        double centerX = player.getX() + ClientState.offsetX;
        double centerZ = player.getZ() + ClientState.offsetZ;
        float rotation = mapRotation(player.getYRot());
        double unitsPerPixel = 4.0 / ClientSetup.effectiveZoom();
        double screenX = mouseX - (left + size / 2.0);
        double screenZ = mouseY - (top + size / 2.0);
        double radians = Math.toRadians(rotation);
        double dx = (screenX * Math.cos(radians) + screenZ * Math.sin(radians)) * unitsPerPixel;
        double dz = (-screenX * Math.sin(radians) + screenZ * Math.cos(radians)) * unitsPerPixel;
        return new double[]{centerX + dx, centerZ + dz};
    }

    private static void drawGrid(GuiGraphics graphics, int left, int top, int size) {
        for (int i = 1; i < 8; i++) {
            int x = left + i * size / 8;
            int y = top + i * size / 8;
            graphics.fill(x, top, x + 1, top + size, 0x303F3F3F);
            graphics.fill(left, y, left + size, y + 1, 0x303F3F3F);
        }
    }

    private static float mapRotation(float playerYRot) {
        // fixedRotation rotates the map clockwise from north-up. For player_facing,
        // convert the player's yaw so the facing direction points up on the minimap.
        return ClientState.rotationMode.equals("player_facing")
                ? 180.0f - playerYRot : ClientState.fixedRotation;
    }

    private static Component customTitle() {
        String titleJson = ClientState.titleJson;
        if (titleJson == null || titleJson.isBlank()) {
            cachedTitleJson = "";
            cachedTitle = null;
            return null;
        }
        if (!titleJson.equals(cachedTitleJson)) {
            cachedTitleJson = titleJson;
            try {
                cachedTitle = Component.Serializer.fromJson(titleJson);
            } catch (RuntimeException exception) {
                cachedTitle = null;
            }
            if (cachedTitle == null) {
                cachedTitle = Component.literal(titleJson);
            }
        }
        return cachedTitle;
    }

    private static int playerMarkerSize() {
        return Math.max(2, Math.round(7 * ClientSettings.PLAYER_ICON_SIZE_PERCENT.get() / 100.0f));
    }

    private static int selfMarkerSize() {
        return Math.max(2, Math.round(7 * ClientSettings.SELF_PLAYER_ICON_SIZE_PERCENT.get() / 100.0f));
    }

    private static boolean drawPlayerFace(GuiGraphics graphics, Minecraft minecraft, Player other,
                                          double x, double y, int markerSize) {
        if (minecraft.getConnection() == null) {
            return false;
        }
        var playerInfo = minecraft.getConnection().getPlayerInfo(other.getUUID());
        if (playerInfo == null) {
            return false;
        }
        ResourceLocation skin = playerInfo.getSkinLocation();
        int drawX = (int) Math.round(x - markerSize / 2.0);
        int drawY = (int) Math.round(y - markerSize / 2.0);
        // Face region of the skin texture, then the hat layer on top of it.
        graphics.blit(skin, drawX, drawY, markerSize, markerSize, 8.0f, 8.0f, 8, 8, 64, 64);
        graphics.blit(skin, drawX, drawY, markerSize, markerSize, 40.0f, 8.0f, 8, 8, 64, 64);
        return true;
    }

    private static void drawIcon(GuiGraphics graphics, MapState.Icon icon, double x, double y, double size) {
        int rgb = icon.color() < 0 ? iconColor(icon.iconKey()) & 0xFFFFFF : icon.color() & 0xFFFFFF;
        int argb = (Math.round(icon.alpha() * 255) << 24) | rgb;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(icon.rotation()));
        // Draw at fractional size so small scales stay distinguishable.
        graphics.pose().scale((float) size, (float) size, 1);
        if (!icon.texture().isBlank()) {
            ResourceLocation texture = iconTexture(icon.texture());
            if (texture != null) {
                try {
                    graphics.setColor(((rgb >> 16) & 0xFF) / 255.0f,
                            ((rgb >> 8) & 0xFF) / 255.0f, (rgb & 0xFF) / 255.0f, icon.alpha());
                    graphics.blit(texture, -1, -1, 0, 0, 2, 2, 16, 16, 16, 16);
                } finally {
                    graphics.setColor(1, 1, 1, 1);
                    graphics.pose().popPose();
                }

                return;
            }
        }
        graphics.fill(-1, -1, 1, 1, argb);
        graphics.pose().popPose();
    }

    private static ResourceLocation iconTexture(String id) {
        ResourceLocation texture = ICON_TEXTURES.get(id);
        if (texture == null) {
            texture = ResourceLocation.tryParse(id);
            if (texture != null) {
                ICON_TEXTURES.put(id, texture);
            }
        }
        return texture;
    }

    private static void drawBorder(GuiGraphics graphics, int left, int top, int size) {
        if (!ClientSettings.SHOW_BORDER.get()) {
            return;
        }
        int color = withOpacity(0x00808080, ClientSettings.BORDER_OPACITY_PERCENT.get());
        graphics.fill(left, top, left + size, top + 1, color);
        graphics.fill(left, top + size - 1, left + size, top + size, color);
        graphics.fill(left, top, left + 1, top + size, color);
        graphics.fill(left + size - 1, top, left + size, top + size, color);
    }

    private static int displaySize(int guiWidth, int guiHeight) {
        int minDimension = Math.min(guiWidth, guiHeight);
        int maximumSize = Math.max(1, minDimension - MARGIN * 2);
        if (ClientSetup.isHandheldMode()) {
            return Math.min(maximumSize, Math.max(1,
                    Math.round(minDimension * ClientSettings.HANDHELD_SIZE_PERCENT.get() / 100.0f)));
        }
        if (ClientSetup.isExpanded()) {
            return Math.min(maximumSize, Math.max(1,
                    Math.round(minDimension * ClientSettings.EXPANDED_SIZE_PERCENT.get() / 100.0f)));
        }
        return Math.min(maximumSize, Math.max(1, ClientSettings.COMPACT_SIZE.get()));
    }

    private static void displayOrigin(int guiWidth, int guiHeight, int size, int[] origin) {
        if (ClientSetup.isHandheldMode()) {
            origin[0] = (guiWidth - size) / 2;
            origin[1] = Math.max(MARGIN, guiHeight - EXPERIENCE_BAR_HEIGHT - HANDHELD_BOTTOM_GAP - size);
        } else if (ClientSetup.isExpanded()) {
            origin[0] = (guiWidth - size) / 2;
            origin[1] = (guiHeight - size) / 2;
        } else {
            switch (ClientSettings.ANCHOR.get()) {
                case TOP_LEFT -> {
                    origin[0] = MARGIN;
                    origin[1] = MARGIN;
                }
                case BOTTOM_RIGHT -> {
                    origin[0] = guiWidth - size - MARGIN;
                    origin[1] = guiHeight - size - MARGIN;
                }
                case BOTTOM_LEFT -> {
                    origin[0] = MARGIN;
                    origin[1] = guiHeight - size - MARGIN;
                }
                case CENTER -> {
                    origin[0] = (guiWidth - size) / 2;
                    origin[1] = (guiHeight - size) / 2;
                }
                case TOP_RIGHT -> {
                    origin[0] = guiWidth - size - MARGIN;
                    origin[1] = MARGIN;
                }
            }
        }
    }

    private static int withOpacity(int rgb, int opacityPercent) {
        int alpha = Math.max(0, Math.min(255, Math.round(opacityPercent * 255.0f / 100.0f)));
        return (alpha << 24) | (rgb & 0x00FFFFFF);
    }

    private static void drawShape(GuiGraphics graphics, MapState.Shape shape, int left, int top, int size,
                                  ScreenTransform transform) {
        int pointCount = shape.points().size();
        ensureShapeBuffers(pointCount);
        double[] screenX = SHAPE_SCREEN_X;
        double[] screenY = SHAPE_SCREEN_Y;
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < pointCount; i++) {
            MapState.Point point = shape.points().get(i);
            transform.apply(point.x(), point.z(), screenX, screenY, i);
            if (!Double.isFinite(screenX[i]) || !Double.isFinite(screenY[i])) {
                return;
            }
            minX = Math.min(minX, screenX[i]);
            minY = Math.min(minY, screenY[i]);
            maxX = Math.max(maxX, screenX[i]);
            maxY = Math.max(maxY, screenY[i]);
        }
        String type = shape.type();
        double padding = effectiveLineWidth(shape.lineWidth(), size) + 2;
        if ("circle".equalsIgnoreCase(type) && pointCount >= 2) {
            padding += Math.hypot(screenX[1] - screenX[0], screenY[1] - screenY[0]);
        }
        if (maxX + padding < left || minX - padding > left + size
                || maxY + padding < top || minY - padding > top + size) {
            return;
        }
        int alpha = Math.max(0, Math.min(255, Math.round(shape.fillAlpha() * 255.0f)));
        int color = (alpha << 24) | shape.color();
        int lineAlpha = Math.max(0, Math.min(255, Math.round(shape.lineAlpha() * 255.0f)));
        int lineColor = (lineAlpha << 24) | shape.color();
        if ("rect".equalsIgnoreCase(type) && pointCount >= 2) {
            fillRectangle(graphics, screenX[0], screenY[0], screenX[1], screenY[1],
                    color, left, top, size);
            double leftEdge = Math.min(screenX[0], screenX[1]);
            double rightEdge = Math.max(screenX[0], screenX[1]);
            double topEdge = Math.min(screenY[0], screenY[1]);
            double bottomEdge = Math.max(screenY[0], screenY[1]);
            drawLine(graphics, leftEdge, topEdge, rightEdge, topEdge, lineColor, shape.lineWidth(), left, top, size);
            drawLine(graphics, rightEdge, topEdge, rightEdge, bottomEdge, lineColor, shape.lineWidth(), left, top, size);
            drawLine(graphics, rightEdge, bottomEdge, leftEdge, bottomEdge, lineColor, shape.lineWidth(), left, top, size);
            drawLine(graphics, leftEdge, bottomEdge, leftEdge, topEdge, lineColor, shape.lineWidth(), left, top, size);
        } else if ("circle".equalsIgnoreCase(type) && pointCount >= 2) {
            double radius = Math.hypot(screenX[1] - screenX[0], screenY[1] - screenY[0]);
            if (!Double.isFinite(radius)) {
                return;
            }
            fillCircle(graphics, screenX[0], screenY[0], radius, color, left, top, size);
            drawCircle(graphics, screenX[0], screenY[0], radius,
                    lineColor, shape.lineWidth(), left, top, size);
        } else if ("polygon".equalsIgnoreCase(type) && pointCount >= 3) {
            fillPolygon(graphics, screenX, screenY, pointCount, color, left, top, size);
            drawClosedPath(graphics, screenX, screenY, pointCount, lineColor, shape.lineWidth(), left, top, size);
        } else {
            for (int i = 1; i < pointCount; i++) {
                drawLine(graphics, screenX[i - 1], screenY[i - 1],
                        screenX[i], screenY[i], lineColor, shape.lineWidth(), left, top, size);
            }
        }
    }

    private static void drawClosedPath(GuiGraphics graphics, double[] screenX, double[] screenY,
                                       int pointCount, int color, float lineWidth,
                                       int clipLeft, int clipTop, int clipSize) {
        for (int i = 0; i < pointCount; i++) {
            int next = (i + 1) % pointCount;
            drawLine(graphics, screenX[i], screenY[i], screenX[next], screenY[next],
                    color, lineWidth, clipLeft, clipTop, clipSize);
        }
    }

    private static void fillCircle(GuiGraphics graphics, double centerX, double centerY,
                                   double radius, int color, int clipLeft, int clipTop, int clipSize) {
        int firstY = Math.max(clipTop, (int) Math.ceil(centerY - radius));
        int lastY = Math.min(clipTop + clipSize - 1, (int) Math.floor(centerY + radius));
        for (int y = firstY; y <= lastY; y++) {
            double dy = y + 0.5 - centerY;
            double halfWidth = Math.sqrt(Math.max(0, radius * radius - dy * dy));
            double left = Math.max(clipLeft, centerX - halfWidth);
            double right = Math.min(clipLeft + clipSize, centerX + halfWidth);
            if (right > left) {
                fillAt(graphics, left, y, right, y + 1, color);
            }
        }
    }

    private static void drawCircle(GuiGraphics graphics, double centerX, double centerY,
                                   double radius, int color, float lineWidth,
                                   int clipLeft, int clipTop, int clipSize) {
        if (!Double.isFinite(radius)) {
            return;
        }
        double clipRight = clipLeft + clipSize;
        double clipBottom = clipTop + clipSize;
        double nearestX = Math.max(clipLeft, Math.min(centerX, clipRight));
        double nearestY = Math.max(clipTop, Math.min(centerY, clipBottom));
        double minDistance = Math.hypot(centerX - nearestX, centerY - nearestY);
        double maxDistance = Math.max(
                Math.max(Math.hypot(centerX - clipLeft, centerY - clipTop),
                        Math.hypot(centerX - clipRight, centerY - clipTop)),
                Math.max(Math.hypot(centerX - clipLeft, centerY - clipBottom),
                        Math.hypot(centerX - clipRight, centerY - clipBottom)));
        double strokeWidth = effectiveLineWidth(lineWidth, clipSize);
        if (radius + strokeWidth / 2.0 < minDistance || radius - strokeWidth / 2.0 > maxDistance) {
            return;
        }
        int steps = Math.max(16, Math.min(1024, (int) Math.ceil(radius * Math.PI * 2)));
        double previousX = centerX + radius;
        double previousY = centerY;
        double stepAngle = Math.PI * 2 / steps;
        double cosStep = Math.cos(stepAngle);
        double sinStep = Math.sin(stepAngle);
        for (int i = 1; i <= steps; i++) {
            double offsetX = previousX - centerX;
            double offsetY = previousY - centerY;
            double x = centerX + offsetX * cosStep - offsetY * sinStep;
            double y = centerY + offsetX * sinStep + offsetY * cosStep;
            double padding = strokeWidth;
            if (Math.max(previousX, x) + padding >= clipLeft
                    && Math.min(previousX, x) - padding <= clipRight
                    && Math.max(previousY, y) + padding >= clipTop
                    && Math.min(previousY, y) - padding <= clipBottom) {
                drawLine(graphics, previousX, previousY, x, y, color, lineWidth, clipLeft, clipTop, clipSize);
            }
            previousX = x;
            previousY = y;
        }
    }

    private static void fillRectangle(GuiGraphics graphics, double x1, double y1, double x2, double y2,
                                      int color, int clipLeft, int clipTop, int clipSize) {
        double left = Math.max(clipLeft, Math.min(x1, x2));
        double top = Math.max(clipTop, Math.min(y1, y2));
        double right = Math.min(clipLeft + clipSize, Math.max(x1, x2));
        double bottom = Math.min(clipTop + clipSize, Math.max(y1, y2));
        if (right > left && bottom > top) {
            fillAt(graphics, left, top, right, bottom, color);
        }
    }

    private static void fillPolygon(GuiGraphics graphics, double[] screenX, double[] screenY, int pointCount,
                                    int color, int clipLeft, int clipTop, int clipSize) {
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < pointCount; i++) {
            minY = Math.min(minY, screenY[i]);
            maxY = Math.max(maxY, screenY[i]);
        }
        if (maxY <= clipTop || minY >= clipTop + clipSize) {
            return;
        }
        int firstY = Math.max(clipTop, (int) Math.ceil(minY));
        int lastY = Math.min(clipTop + clipSize - 1, (int) Math.floor(maxY));
        double[] intersections = POLYGON_INTERSECTIONS;
        for (int y = firstY; y <= lastY; y++) {
            int intersectionCount = 0;
            double scanY = y + 0.5;
            for (int i = 0; i < pointCount; i++) {
                int next = (i + 1) % pointCount;
                double y1 = screenY[i];
                double y2 = screenY[next];
                if ((y1 <= scanY && y2 > scanY) || (y2 <= scanY && y1 > scanY)) {
                    intersections[intersectionCount++] = screenX[i]
                            + (scanY - y1) * (screenX[next] - screenX[i]) / (y2 - y1);
                }

            }
            java.util.Arrays.sort(intersections, 0, intersectionCount);
            for (int i = 0; i + 1 < intersectionCount; i += 2) {
                double left = Math.max(clipLeft, intersections[i]);
                double right = Math.min(clipLeft + clipSize, intersections[i + 1]);
                if (right > left) {
                    fillAt(graphics, left, y, right, y + 1, color);
                }
            }
        }
    }

    private static void ensureShapeBuffers(int pointCount) {
        if (pointCount <= SHAPE_SCREEN_X.length) {
            return;
        }
        int capacity = Integer.highestOneBit(pointCount - 1) << 1;
        SHAPE_SCREEN_X = java.util.Arrays.copyOf(SHAPE_SCREEN_X, capacity);
        SHAPE_SCREEN_Y = java.util.Arrays.copyOf(SHAPE_SCREEN_Y, capacity);
        POLYGON_INTERSECTIONS = java.util.Arrays.copyOf(POLYGON_INTERSECTIONS, capacity);
    }

    private static void drawLine(GuiGraphics graphics, double x1, double y1, double x2, double y2,
                                 int color, float lineWidth, int clipLeft, int clipTop, int clipSize) {
        int thickness = Math.max(1, (int) Math.round(effectiveLineWidth(lineWidth, clipSize)));
        int alpha = color >>> 24;
        if (alpha == 0) {
            return;
        }
        double padding = (thickness + 2) / 2.0 + 1;
        double minX = clipLeft - padding;
        double minY = clipTop - padding;
        double maxX = clipLeft + clipSize + padding;
        double maxY = clipTop + clipSize + padding;
        double dx = x2 - x1;
        double dy = y2 - y1;
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) {
            return;
        }
        double start = 0;
        double end = 1;
        if (dx == 0) {
            if (x1 < minX || x1 > maxX) return;
        } else {
            double first = (minX - x1) / dx;
            double second = (maxX - x1) / dx;
            start = Math.max(start, Math.min(first, second));
            end = Math.min(end, Math.max(first, second));
            if (start > end) return;
        }
        if (dy == 0) {
            if (y1 < minY || y1 > maxY) return;
        } else {
            double first = (minY - y1) / dy;
            double second = (maxY - y1) / dy;
            start = Math.max(start, Math.min(first, second));
            end = Math.min(end, Math.max(first, second));
            if (start > end) return;
        }
        double clippedX1 = x1 + start * dx;
        double clippedY1 = y1 + start * dy;
        double clippedX2 = x1 + end * dx;
        double clippedY2 = y1 + end * dy;
        x1 = clippedX1;
        y1 = clippedY1;
        x2 = clippedX2;
        y2 = clippedY2;
        double length = Math.hypot(x2 - x1, y2 - y1);
        int edgeAlpha = Math.round(alpha * 0.35f);
        if (edgeAlpha > 0) {
            int edgeColor = (edgeAlpha << 24) | (color & 0x00FFFFFF);
            drawStroke(graphics, x1, y1, x2, y2, length, thickness + 2, edgeColor);
        }
        drawStroke(graphics, x1, y1, x2, y2, length, thickness, color);
    }

    private static void drawStroke(GuiGraphics graphics, double x1, double y1, double x2, double y2,
                                   double length, int thickness, int color) {
        if (length < 1.0e-6) {
            double halfThickness = thickness / 2.0;
            fillAt(graphics, x1 - halfThickness, y1 - halfThickness,
                    x1 + halfThickness, y1 + halfThickness, color);
            return;
        }

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x1, y1, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(y2 - y1, x2 - x1)));
        pose.translate(0, -thickness / 2.0, 0);
        graphics.fill(0, 0, Math.max(1, (int) Math.ceil(length)), thickness, color);
        pose.popPose();
    }

    private static void fillAt(GuiGraphics graphics, double left, double top, double right, double bottom, int color) {
        int baseX = (int) Math.floor(left);
        int baseY = (int) Math.floor(top);
        graphics.pose().pushPose();
        graphics.pose().translate((float) (left - baseX), (float) (top - baseY), 0);
        graphics.fill(baseX, baseY, baseX + Math.max(1, (int) Math.ceil(right - left)),
                baseY + Math.max(1, (int) Math.ceil(bottom - top)), color);
        graphics.pose().popPose();
    }

    private static double interpolatedX(net.minecraft.world.entity.Entity entity, float partialTick) {
        return entity.xo + (entity.getX() - entity.xo) * partialTick;
    }

    private static double interpolatedZ(net.minecraft.world.entity.Entity entity, float partialTick) {
        return entity.zo + (entity.getZ() - entity.zo) * partialTick;
    }

    private static float interpolatedRotation(Player player, float partialTick) {
        return player.yRotO + (player.getYRot() - player.yRotO) * partialTick;
    }

    private static int iconColor(String key) {
        if ("spike".equalsIgnoreCase(key) || "bomb".equalsIgnoreCase(key)
                || "enemy".equalsIgnoreCase(key)) {
            return 0xFFFF5555;
        }
        if ("ally".equalsIgnoreCase(key) || "friend".equalsIgnoreCase(key)) {
            return 0xFF55AAFF;
        }
        return 0xFFFFFF55;
    }

    private static boolean intersectsViewport(double x, double y, double radius,
                                              int left, int top, int size) {
        return x + radius >= left && x - radius <= left + size
                && y + radius >= top && y - radius <= top + size;
    }

    private static double effectiveLineWidth(float lineWidth, int clipSize) {
        return Float.isFinite(lineWidth) ? Math.min(clipSize, Math.max(1, lineWidth)) : 1;
    }

    private static MapState.EntityRule ruleFor(Player player) {
        String playerId = player.getUUID().toString();
        String playerName = player.getGameProfile().getName();
        String playerTeam = player.getTeam() == null ? null : player.getTeam().getName();
        for (MapState.EntityRule rule : ClientState.entityRules) {
            if (rule.target().equals(playerId) || rule.target().equals(playerName)) {
                return rule;
            }
            if (playerTeam != null && rule.target().startsWith("team:")
                    && rule.target().regionMatches("team:".length(), playerTeam, 0, playerTeam.length())
                    && rule.target().length() == "team:".length() + playerTeam.length()) {
                return rule;
            }
        }
        return null;
    }

    private record ScreenTransform(double originX, double originY, double centerX, double centerZ,
                                   double pixelsPerWorldUnit, double cos, double sin) {
        private void apply(double worldX, double worldZ, double[] result) {
            double dx = (worldX - centerX) * pixelsPerWorldUnit;
            double dz = (worldZ - centerZ) * pixelsPerWorldUnit;
            result[0] = originX + dx * cos - dz * sin;
            result[1] = originY + dx * sin + dz * cos;
        }

        private void apply(double worldX, double worldZ, double[] screenX, double[] screenY, int index) {
            double dx = (worldX - centerX) * pixelsPerWorldUnit;
            double dz = (worldZ - centerZ) * pixelsPerWorldUnit;
            screenX[index] = originX + dx * cos - dz * sin;
            screenY[index] = originY + dx * sin + dz * cos;
        }
    }
}
