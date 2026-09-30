package io.github.lyne324.mapscript;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.lyne324.mapscript.client.MinimapOverlay;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    public static KeyMapping toggleKey;
    public static KeyMapping expandedKey;
    public static boolean visible = true;
    public static boolean expanded;
    public static double zoom = 1.0;
    private static boolean toggleKeyDown;
    private static boolean expandedKeyDown;
    private static boolean mouseReleasedForExpanded;

    private ClientSetup() {}

    public static void init() {
        MapScript.LOGGER.info("Initializing MapScript client setup");
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientSetup::registerKeyMappings);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::clientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::mouseScrolled);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::mouseButton);
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Post event) -> {
            if (VanillaGuiOverlay.HOTBAR.type().equals(event.getOverlay())) {
                MinimapOverlay.render(event.getGuiGraphics());
            }
        });
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        toggleKey = new KeyMapping("key.mapscript.toggle", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_M, "key.categories.mapscript");
        event.register(toggleKey);
        expandedKey = new KeyMapping("key.mapscript.expanded", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_N, "key.categories.mapscript");
        event.register(expandedKey);
        MapScript.LOGGER.info("Registered MapScript minimap toggle key");
    }

    private static void clientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END && toggleKey != null) {
            boolean keyDown = toggleKey.isDown();
            if (keyDown && !toggleKeyDown) {
                visible = !visible;
            }
            toggleKeyDown = keyDown;
            if (expandedKey != null) {
                boolean expandedDown = expandedKey.isDown();
                if (expandedDown && !expandedKeyDown) {
                    expanded = !expanded;
                    updateMouseCapture();
                }
                expandedKeyDown = expandedDown;
            }
        }
    }

    private static void mouseScrolled(InputEvent.MouseScrollingEvent event) {
        if (!expanded) {
            return;
        }
        double delta = event.getScrollDelta();
        if (delta != 0) {
            zoom = Math.max(0.5, Math.min(4.0, zoom + delta * 0.25));
            event.setCanceled(true);
        }
    }

    private static void mouseButton(InputEvent.MouseButton.Pre event) {
        if (expanded) {
            event.setCanceled(true);
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        var window = minecraft.getWindow();
        double x = minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double y = minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        MinimapOverlay.handleClick(x, y, event.getButton(),
                window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    private static void updateMouseCapture() {
        Minecraft minecraft = Minecraft.getInstance();
        if (expanded && !mouseReleasedForExpanded) {
            minecraft.mouseHandler.releaseMouse();
            mouseReleasedForExpanded = true;
        } else if (!expanded && mouseReleasedForExpanded
                && minecraft.screen == null) {
            minecraft.mouseHandler.grabMouse();
            mouseReleasedForExpanded = false;
        }
    }
}
