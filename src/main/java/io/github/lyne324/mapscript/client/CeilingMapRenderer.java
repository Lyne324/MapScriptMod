package io.github.lyne324.mapscript.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

public final class CeilingMapRenderer {
    private static final int TEXTURE_SIZE = 128;
    private static final int SCAN_DEPTH = 24;
    private static final long UPDATE_INTERVAL_TICKS = 20;

    private static ClientLevel cachedLevel;
    private static DynamicTexture texture;
    private static ResourceLocation textureLocation;
    private static int cachedCenterX;
    private static int cachedCenterZ;
    private static int cachedFloorY;
    private static int cachedCellSize;
    private static long lastUpdateTick = Long.MIN_VALUE;
    private static int visibleSamples;

    private CeilingMapRenderer() {}

    public static boolean renderIfIndoors(GuiGraphics graphics, int left, int top, int size,
                                          double centerX, double centerZ, float rotation,
                                          double worldUnitsPerPixel, ClientLevel level,
                                          BlockPos playerPosition) {
        int blockingHeight = level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                playerPosition.getX(), playerPosition.getZ());
        if (blockingHeight <= playerPosition.getY()) {
            return false;
        }

        int floorY = playerPosition.getY() - 1;
        int targetCenterX = (int) Math.floor(centerX);
        int targetCenterZ = (int) Math.floor(centerZ);
        int cellSize = Math.max(1, (int) Math.ceil(
                size * worldUnitsPerPixel * Math.sqrt(2.0) / TEXTURE_SIZE));
        long gameTime = level.getGameTime();
        boolean teleported = cachedLevel == level
                && (Math.abs(targetCenterX - cachedCenterX) >= TEXTURE_SIZE * cellSize / 4
                || Math.abs(targetCenterZ - cachedCenterZ) >= TEXTURE_SIZE * cellSize / 4);
        boolean refresh = cachedLevel != level || cachedCellSize != cellSize || cachedFloorY != floorY
                || teleported || lastUpdateTick > gameTime
                || gameTime - lastUpdateTick >= UPDATE_INTERVAL_TICKS;
        if (refresh) {
            refresh(level, targetCenterX, targetCenterZ, floorY, cellSize, gameTime);
        }
        if (visibleSamples == 0 || textureLocation == null) {
            return false;
        }

        double imageWidth = TEXTURE_SIZE * (double) cachedCellSize / worldUnitsPerPixel;
        double imageHeight = imageWidth;
        double imageCenterX = left + size / 2.0 + (cachedCenterX - centerX) / worldUnitsPerPixel;
        double imageCenterY = top + size / 2.0 + (cachedCenterZ - centerZ) / worldUnitsPerPixel;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(imageCenterX, imageCenterY, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(rotation));
        pose.translate(-imageWidth / 2.0, -imageHeight / 2.0, 0);
        graphics.blit(textureLocation, 0, 0, (int) Math.ceil(imageWidth), (int) Math.ceil(imageHeight),
                0, 0, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
        pose.popPose();
        return true;
    }

    private static void refresh(ClientLevel level, int centerX, int centerZ, int floorY,
                                int cellSize, long gameTime) {
        ensureTexture();
        NativeImage pixels = texture.getPixels();
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        visibleSamples = 0;
        for (int z = 0; z < TEXTURE_SIZE; z++) {
            int worldZ = (int) Math.floor(centerZ + (z + 0.5 - TEXTURE_SIZE / 2.0) * cellSize);
            for (int x = 0; x < TEXTURE_SIZE; x++) {
                int worldX = (int) Math.floor(centerX + (x + 0.5 - TEXTURE_SIZE / 2.0) * cellSize);
                int color = sampleColumn(level, worldX, worldZ, floorY, position);
                pixels.setPixelRGBA(x, z, color == 0 ? 0 : toNativePixel(color));
                if (color != 0) {
                    visibleSamples++;
                }
            }
        }
        texture.upload();
        cachedLevel = level;
        cachedCenterX = centerX;
        cachedCenterZ = centerZ;
        cachedFloorY = floorY;
        cachedCellSize = cellSize;
        lastUpdateTick = gameTime;
    }

    private static int sampleColumn(ClientLevel level, int x, int z, int floorY,
                                    BlockPos.MutableBlockPos position) {
        int minY = Math.max(level.getMinBuildHeight(), floorY - SCAN_DEPTH + 1);
        for (int y = floorY; y >= minY; y--) {
            position.set(x, y, z);
            if (!level.hasChunkAt(position)) {
                return 0;
            }
            BlockState state = level.getBlockState(position);
            if (state.isAir()) {
                continue;
            }
            MapColor mapColor = state.getMapColor(level, position);
            if (mapColor != MapColor.NONE && mapColor.col != 0) {
                return 0xFF000000 | mapColor.col;
            }
        }
        return 0;
    }

    private static int toNativePixel(int argb) {
        int red = argb >>> 16 & 0xFF;
        int green = argb >>> 8 & 0xFF;
        int blue = argb & 0xFF;
        int alpha = argb >>> 24;
        return alpha << 24 | blue << 16 | green << 8 | red;
    }

    private static void ensureTexture() {
        if (texture != null) {
            return;
        }
        texture = new DynamicTexture(TEXTURE_SIZE, TEXTURE_SIZE, false);
        textureLocation = Minecraft.getInstance().getTextureManager()
                .register("mapscript/ceiling_map", texture);
        texture.setFilter(true, false);
    }
}
