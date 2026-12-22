package io.github.lyne324.mapscript;

import com.mojang.logging.LogUtils;
import io.github.lyne324.mapscript.network.NetworkHandler;
import io.github.lyne324.mapscript.network.MapStatePacket;
import io.github.lyne324.mapscript.script.ScriptCommand;
import io.github.lyne324.mapscript.datapack.DatapackStateBridge;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;

@Mod(MapScript.MOD_ID)
public final class MapScript {
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final String MOD_ID = "mapscript";
    public static final String BUILD_MARKER = "mapscript-debug-20260928-3";
    public static final MapState STATE = new MapState();

    public MapScript() {
        LOGGER.info("MapScript {} initializing", BUILD_MARKER);
        NetworkHandler.init();
        MinecraftForge.EVENT_BUS.addListener(MapScript::registerCommands);
        MinecraftForge.EVENT_BUS.addListener(MapScript::serverTick);
        MinecraftForge.EVENT_BUS.addListener(MapScript::playerLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(MapScript::playerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(MapScript::playerRespawned);
        MinecraftForge.EVENT_BUS.addListener(MapScript::playerChangedDimension);
        MinecraftForge.EVENT_BUS.addListener(MapScript::entityDied);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::init);
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        ScriptCommand.register(event.getDispatcher());
        LOGGER.info("Registered MapScript commands");
    }

    private static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.getServer().getTickCount() % 2 == 0) {
            DatapackStateBridge.process(event.getServer());
            STATE.expireTimedIcons(event.getServer().getTickCount());
            STATE.expireTimedShapes(event.getServer().getTickCount());
            STATE.runCallbacks(event.getServer());
            STATE.sync(event.getServer());
        }
    }

    private static void playerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LOGGER.info("Sending initial MapScript state to {} (icons={}, shapes={})",
                    player.getGameProfile().getName(), STATE.icons.size(), STATE.shapes.size());
            NetworkHandler.sendToPlayer(player, MapStatePacket.from(STATE, player));
            ScriptCommand.resetHandheld(player);
            dispatchPlayerEvent("player_join", player, "", "");
        }
    }

    private static void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player instanceof ServerPlayer serverPlayer) {
            dispatchPlayerEvent("player_leave", serverPlayer, "", "");
            STATE.removePlayer(player.getUUID());
        }
    }

    private static void playerRespawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            dispatchPlayerEvent("player_respawn", player, "", "");
        }
    }

    private static void playerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            dispatchPlayerEvent("player_dimension_change", player,
                    event.getFrom().location().toString(), event.getTo().location().toString());
        }
    }

    private static void entityDied(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            dispatchPlayerEvent("player_death", player, "", "");
        }
    }

    private static void dispatchPlayerEvent(String type, ServerPlayer player,
                                            String fromDimension, String toDimension) {
        STATE.dispatchGameEvent(new MapState.GameEvent(type,
                player.getGameProfile().getName(), player.getUUID(), MapState.teamNameOf(player),
                player.serverLevel().dimension().location().toString(),
                player.getX(), player.getY(), player.getZ(),
                fromDimension, toDimension));
    }
}
