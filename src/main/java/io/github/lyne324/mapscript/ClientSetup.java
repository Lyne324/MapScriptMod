package io.github.lyne324.mapscript;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.lyne324.mapscript.client.MinimapOverlay;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    public static KeyMapping toggleKey;
    public static boolean visible = true;
    private static boolean toggleKeyDown;

    private ClientSetup() {}

    public static void init() {
        MapScript.LOGGER.info("Initializing MapScript client setup");
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientSetup::registerKeyMappings);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::clientTick);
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
        MapScript.LOGGER.info("Registered MapScript minimap toggle key");
    }

    private static void clientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END && toggleKey != null) {
            boolean keyDown = toggleKey.isDown();
            if (keyDown && !toggleKeyDown) {
                visible = !visible;
            }
            toggleKeyDown = keyDown;
        }
    }
}
