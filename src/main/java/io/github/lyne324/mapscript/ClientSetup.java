package io.github.lyne324.mapscript;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.lyne324.mapscript.client.MinimapOverlay;
import io.github.lyne324.mapscript.client.ClientSettings;
import io.github.lyne324.mapscript.client.MinimapSettingsScreen;
import io.github.lyne324.mapscript.client.MinimapDisplayState;
import io.github.lyne324.mapscript.client.OverviewMapRenderer;
import io.github.lyne324.mapscript.network.ClientState;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    public static KeyMapping toggleKey;
    public static KeyMapping expandedKey;
    public static KeyMapping zoomResetKey;
    public static double zoom = 1.0;
    public static double handheldZoom = 1.0;
    private static final MinimapDisplayState DISPLAY_STATE = new MinimapDisplayState();
    private static boolean toggleKeyDown;
    private static boolean expandedKeyDown;
    private static boolean zoomResetKeyDown;
    private static boolean mouseReleasedForMap;
    private static int hoverTickCounter;

    private ClientSetup() {}

    public static void init() {
        MapScript.LOGGER.info("Initializing MapScript client setup");
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientSettings.SPEC);
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (minecraft, parent) -> new MinimapSettingsScreen(parent)));
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientSetup::registerKeyMappings);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientSetup::registerReloadListeners);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::clientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::mouseScrolled);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::mouseButton);
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Post event) -> {
            if (VanillaGuiOverlay.HOTBAR.type().equals(event.getOverlay())) {
                MinimapOverlay.render(event.getGuiGraphics(), event.getPartialTick());
            }
        });
    }

    private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void unused, ResourceManager resourceManager, ProfilerFiller profiler) {
                OverviewMapRenderer.clearCache();
            }
        });
    }

    public static void setHandheldMode(boolean enabled) {
        DISPLAY_STATE.setHandheldMode(enabled);
        updateMouseCapture();
    }

    public static boolean isVisible() {
        return DISPLAY_STATE.isVisible();
    }

    public static boolean isExpanded() {
        return DISPLAY_STATE.isExpanded();
    }

    public static boolean isHandheldMode() {
        return DISPLAY_STATE.isHandheldMode();
    }

    public static void setHandheldZoom(double zoom) {
        if (Double.isFinite(zoom)) {
            handheldZoom = Math.max(0.5, Math.min(8.0, zoom));
        }
    }

    public static double effectiveZoom() {
        return DISPLAY_STATE.isHandheldMode() ? handheldZoom : zoom;
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        toggleKey = new KeyMapping("key.mapscript.toggle", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_M, "key.categories.mapscript");
        event.register(toggleKey);
        expandedKey = new KeyMapping("key.mapscript.expanded", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_N, "key.categories.mapscript");
        event.register(expandedKey);
        zoomResetKey = new KeyMapping("key.mapscript.zoom_reset", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R, "key.categories.mapscript");
        event.register(zoomResetKey);
        MapScript.LOGGER.info("Registered MapScript minimap toggle key");
    }

    private static void clientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END && toggleKey != null) {
            DISPLAY_STATE.setServerVisibilityAllowed(ClientState.minimapVisible);
            DISPLAY_STATE.setVisibilityPolicy(ClientState.visibilityPolicy);
            Minecraft minecraft = Minecraft.getInstance();
            boolean inputEnabled = minecraft.screen == null;
            boolean keyDown = inputEnabled && toggleKey.isDown();
            if (keyDown && !toggleKeyDown) {
                DISPLAY_STATE.toggleClientVisibility();
            }
            toggleKeyDown = keyDown;
            if (expandedKey != null) {
                boolean expandedDown = inputEnabled && expandedKey.isDown();
                if (expandedDown && !expandedKeyDown) {
                    DISPLAY_STATE.toggleExpanded();
                }
                expandedKeyDown = expandedDown;
            }
            if (zoomResetKey != null) {
                boolean zoomResetDown = inputEnabled && zoomResetKey.isDown();
                if (zoomResetDown && !zoomResetKeyDown && DISPLAY_STATE.isExpanded()) {
                    zoom = 1.0;
                }
                zoomResetKeyDown = zoomResetDown;
            }
            updateMouseCapture();
            if (++hoverTickCounter % 2 == 0 && minecraft.screen == null
                    && DISPLAY_STATE.shouldCaptureMouse()) {
                var window = minecraft.getWindow();
                double x = minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
                double y = minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
                MinimapOverlay.sendHover(x, y, window.getGuiScaledWidth(), window.getGuiScaledHeight());
            }
        }
    }

    private static void mouseScrolled(InputEvent.MouseScrollingEvent event) {
        if (!DISPLAY_STATE.isExpanded() || Minecraft.getInstance().screen != null) {
            return;
        }
        double delta = event.getScrollDelta();
        if (delta != 0) {
            zoom = Math.max(0.5, Math.min(8.0, zoom + delta * 0.25));
            event.setCanceled(true);
        }
    }

    private static void mouseButton(InputEvent.MouseButton.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null) {
            return;
        }
        if (DISPLAY_STATE.isVisible() && DISPLAY_STATE.isHandheldMode()) {
            event.setCanceled(true);
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        var window = minecraft.getWindow();
        double x = minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double y = minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        if (MinimapOverlay.handleClick(x, y, event.getButton(),
                window.getGuiScaledWidth(), window.getGuiScaledHeight())) {
            event.setCanceled(true);
        }
    }

    private static void updateMouseCapture() {
        Minecraft minecraft = Minecraft.getInstance();
        boolean mapCapturesMouse = DISPLAY_STATE.shouldCaptureMouse();
        if (mapCapturesMouse && minecraft.screen != null) {
            mouseReleasedForMap = false;
            return;
        }
        if (mapCapturesMouse && !mouseReleasedForMap) {
            minecraft.mouseHandler.releaseMouse();
            mouseReleasedForMap = true;
        } else if (!mapCapturesMouse && mouseReleasedForMap
                && minecraft.screen == null) {
            minecraft.mouseHandler.grabMouse();
            mouseReleasedForMap = false;
        }
    }
}
