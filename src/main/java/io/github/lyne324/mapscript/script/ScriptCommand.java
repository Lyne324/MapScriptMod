package io.github.lyne324.mapscript.script;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.arguments.ComponentArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import io.github.lyne324.mapscript.network.NetworkHandler;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import java.util.Arrays;
import java.util.List;

public final class ScriptCommand {
    private static final Map<UUID, Boolean> HANDHELD_MODE = new ConcurrentHashMap<>();

    private ScriptCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var scriptRun = Commands.literal("run")
                .then(Commands.argument("script_and_args", StringArgumentType.greedyString())
                        .executes(context -> run(context.getSource(),
                                StringArgumentType.getString(context, "script_and_args"))));
        var script = Commands.literal("script").then(scriptRun);
        var minimap = Commands.literal("minimap")
                .requires(source -> source.hasPermission(2))
                .then(script)
                .then(Commands.literal("debug")
                        .executes(context -> debug(context.getSource())))
                .then(Commands.literal("reset")
                        .executes(context -> reset(context.getSource())))
                .then(Commands.literal("visibility")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.literal("on")
                                        .executes(context -> setMinimapVisibility(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), true)))
                                .then(Commands.literal("off")
                                        .executes(context -> setMinimapVisibility(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), false)))))
                .then(Commands.literal("rotation")
                        .then(Commands.literal("north_up")
                                .executes(context -> setRotation(context.getSource(), "north_up", 0.0f)))
                        .then(Commands.literal("player_facing")
                                .executes(context -> setRotation(context.getSource(), "player_facing",
                                        io.github.lyne324.mapscript.MapScript.STATE.fixedRotation)))
                        .then(Commands.literal("fixed")
                                .then(Commands.argument("angle", FloatArgumentType.floatArg())
                                        .executes(context -> setRotation(context.getSource(), "fixed",
                                                FloatArgumentType.getFloat(context, "angle")))))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.literal("north_up")
                                        .executes(context -> setRotation(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), "north_up", 0.0f)))
                                .then(Commands.literal("player_facing")
                                        .executes(context -> setRotation(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), "player_facing",
                                                io.github.lyne324.mapscript.MapScript.STATE.fixedRotation)))
                                .then(Commands.literal("fixed")
                                        .then(Commands.argument("angle", FloatArgumentType.floatArg())
                                                .executes(context -> setRotation(context.getSource(),
                                                        EntityArgument.getPlayers(context, "targets"), "fixed",
                                                        FloatArgumentType.getFloat(context, "angle")))))
                                .then(Commands.literal("reset")
                                        .executes(context -> resetRotation(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"))))))
                .then(Commands.literal("title")
                        .then(Commands.literal("reset")
                                .executes(context -> setTitle(context.getSource(), "")))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.literal("reset")
                                        .executes(context -> resetTitle(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"))))
                                .then(Commands.argument("title", ComponentArgument.textComponent())
                                        .executes(context -> setTitle(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"),
                                                Component.Serializer.toJson(
                                                        ComponentArgument.getComponent(context, "title"))))))
                        .then(Commands.argument("title", ComponentArgument.textComponent())
                                .executes(context -> setTitle(context.getSource(),
                                        Component.Serializer.toJson(
                                                ComponentArgument.getComponent(context, "title"))))))
                .then(Commands.literal("zoom")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("zoom", DoubleArgumentType.doubleArg(0.5, 8.0))
                                        .executes(context -> setHandheldZoom(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"),
                                                DoubleArgumentType.getDouble(context, "zoom"))))))
                .then(Commands.literal("player-markers")
                        .then(Commands.literal("on")
                                .executes(context -> setPlayerMarkers(context.getSource(),
                                        io.github.lyne324.mapscript.MapState.PlayerMarkerMode.ALL)))
                        .then(Commands.literal("team")
                                .executes(context -> setPlayerMarkers(context.getSource(),
                                        io.github.lyne324.mapscript.MapState.PlayerMarkerMode.TEAM)))
                        .then(Commands.literal("off")
                                .executes(context -> setPlayerMarkers(context.getSource(),
                                        io.github.lyne324.mapscript.MapState.PlayerMarkerMode.OFF))))
                .then(Commands.literal("handheld")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> handheld(context.getSource(),
                                        EntityArgument.getPlayers(context, "targets"), null))
                                .then(Commands.literal("on")
                                        .executes(context -> handheld(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), true)))
                                .then(Commands.literal("off")
                                        .executes(context -> handheld(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), false)))
                                .then(Commands.literal("toggle")
                                        .executes(context -> handheld(context.getSource(),
                                                EntityArgument.getPlayers(context, "targets"), null))))
                        .then(Commands.literal("on")
                                .requires(source -> source.getEntity() instanceof ServerPlayer)
                                .executes(context -> handheld(context.getSource(), null)))
                        .then(Commands.literal("off")
                                .requires(source -> source.getEntity() instanceof ServerPlayer)
                                .executes(context -> handheld(context.getSource(), false)))
                        .then(Commands.literal("toggle")
                                .requires(source -> source.getEntity() instanceof ServerPlayer)
                                .executes(context -> handheld(context.getSource(), null)))
                        );
        dispatcher.register(minimap);
    }

    private static int setMinimapVisibility(CommandSourceStack source,
                                            Collection<ServerPlayer> players, boolean visible) {
        int changed = 0;
        for (ServerPlayer player : players) {
            if (io.github.lyne324.mapscript.MapScript.STATE.setMinimapVisible(player.getUUID(), visible)) {
                changed++;
            }
        }
        String state = visible ? "visible" : "hidden";
        String message = "MapScript minimap " + state
                + " for " + changed + " of " + players.size() + " player(s)";
        source.sendSuccess(() -> Component.literal(message), false);
        return players.size();
    }

    private static int setRotation(CommandSourceStack source, String mode, float fixedRotation) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        if (!state.rotationMode.equals(mode) || state.fixedRotation != fixedRotation) {
            state.rotationMode = mode;
            state.fixedRotation = fixedRotation;
            state.markDirty();
            state.syncNow(source.getServer());
        }
        String message = "MapScript minimap rotation set to " + mode
                + ("fixed".equals(mode) ? " (" + fixedRotation + " degrees)" : "")
                + " for all players";
        source.sendSuccess(() -> Component.literal(message), true);
        return 1;
    }

    private static int setTitle(CommandSourceStack source, String titleJson) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        if (!state.titleJson.equals(titleJson)) {
            state.titleJson = titleJson;
            state.markDirty();
            state.syncNow(source.getServer());
        }
        source.sendSuccess(() -> Component.literal(titleJson.isEmpty()
                ? "MapScript minimap title reset to default"
                : "MapScript minimap title updated"), true);
        return 1;
    }

    private static int setRotation(CommandSourceStack source, Collection<ServerPlayer> players,
                                   String mode, float fixedRotation) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        for (ServerPlayer player : players) {
            state.setRotationOverride(player.getUUID(), mode, fixedRotation);
        }
        state.syncNow(source.getServer());
        String message = "MapScript minimap rotation set to " + mode
                + ("fixed".equals(mode) ? " (" + fixedRotation + " degrees)" : "")
                + " for " + players.size() + " player(s)";
        source.sendSuccess(() -> Component.literal(message), true);
        return players.size();
    }

    private static int resetRotation(CommandSourceStack source, Collection<ServerPlayer> players) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        for (ServerPlayer player : players) {
            state.clearRotationOverride(player.getUUID());
        }
        state.syncNow(source.getServer());
        source.sendSuccess(() -> Component.literal(
                "MapScript minimap rotation reset to the global setting for " + players.size() + " player(s)"), true);
        return players.size();
    }

    private static int setTitle(CommandSourceStack source, Collection<ServerPlayer> players, String titleJson) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        for (ServerPlayer player : players) {
            state.setTitleOverride(player.getUUID(), titleJson);
        }
        state.syncNow(source.getServer());
        source.sendSuccess(() -> Component.literal(
                "MapScript minimap title updated for " + players.size() + " player(s)"), true);
        return players.size();
    }

    private static int resetTitle(CommandSourceStack source, Collection<ServerPlayer> players) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        for (ServerPlayer player : players) {
            state.clearTitleOverride(player.getUUID());
        }
        state.syncNow(source.getServer());
        source.sendSuccess(() -> Component.literal(
                "MapScript minimap title reset to the global setting for " + players.size() + " player(s)"), true);
        return players.size();
    }

    private static int setHandheldZoom(CommandSourceStack source, Collection<ServerPlayer> players, double zoom) {
        for (ServerPlayer player : players) {
            NetworkHandler.sendHandheldZoom(player, zoom);
        }
        source.sendSuccess(() -> Component.literal(
                "MapScript handheld minimap zoom set to " + zoom + " for " + players.size() + " player(s)"), true);
        return players.size();
    }

    private static int setPlayerMarkers(CommandSourceStack source,
                                        io.github.lyne324.mapscript.MapState.PlayerMarkerMode mode) {
        io.github.lyne324.mapscript.MapScript.STATE.setPlayerMarkerMode(mode);
        source.sendSuccess(() -> Component.literal("MapScript player markers: "
                + mode.name().toLowerCase(java.util.Locale.ROOT)), true);
        return 1;
    }

    private static int handheld(CommandSourceStack source, Boolean requestedState) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }
        return handheld(source, List.of(player), requestedState);
    }

    private static int handheld(CommandSourceStack source, Collection<ServerPlayer> players, Boolean requestedState) {
        if (players.isEmpty()) {
            source.sendFailure(Component.literal("No players matched the selector"));
            return 0;
        }
        int enabledCount = 0;
        for (ServerPlayer player : players) {
            boolean enabled = requestedState != null
                    ? requestedState
                    : !HANDHELD_MODE.getOrDefault(player.getUUID(), false);
            HANDHELD_MODE.put(player.getUUID(), enabled);
            NetworkHandler.sendHandheldMode(player, enabled);
            if (enabled) {
                enabledCount++;
            }
        }
        String state = requestedState == null ? "toggled" : (enabledCount > 0 ? "enabled" : "disabled");
        source.sendSuccess(() -> Component.literal("MapScript handheld mode " + state
                + " for " + players.size() + " player(s)"), false);
        return players.size();
    }

    public static void resetHandheld(ServerPlayer player) {
        HANDHELD_MODE.remove(player.getUUID());
        NetworkHandler.sendHandheldMode(player, false);
    }

    public static boolean isHandheldEnabled(ServerPlayer player) {
        return HANDHELD_MODE.getOrDefault(player.getUUID(), false);
    }

    private static int run(CommandSourceStack source, String scriptAndArgs) {
        try {
            io.github.lyne324.mapscript.MapScript.LOGGER.info("Received MapScript run command '{}' from {}",
                    scriptAndArgs, source.getTextName());
            if (scriptAndArgs == null || scriptAndArgs.isBlank()) {
                throw new IllegalArgumentException("MapScript script id is required");
            }
            List<String> tokens = Arrays.asList(scriptAndArgs.trim().split("\\s+"));
            String scriptId = tokens.get(0);
            List<String> args = tokens.size() > 1 ? tokens.subList(1, tokens.size()) : List.of();
            io.github.lyne324.mapscript.MapScript.LOGGER.info(
                    "Starting MapScript Lua execution for '{}' (args={})", scriptId, args);
            source.sendSuccess(() -> Component.literal("MapScript: invoking Lua engine"), false);
            try {
                LuaScriptEngine.run(source.getServer(), scriptId, args);
            } catch (LinkageError error) {
                io.github.lyne324.mapscript.MapScript.LOGGER.error(
                        "MapScript Lua engine failed before completion for {}", scriptId, error);
                String message = error.getMessage() == null
                        ? error.getClass().getName() : error.getMessage();
                source.sendFailure(Component.literal("MapScript engine failed: " + message));
                return 0;
            }
            io.github.lyne324.mapscript.MapScript.STATE.syncNow(source.getServer());
            io.github.lyne324.mapscript.MapScript.LOGGER.info("Command executed MapScript script {} by {}",
                    scriptId, source.getTextName());
            source.sendSuccess(() -> Component.literal("MapScript executed: " + scriptId), true);
            return 1;
        } catch (Exception error) {
            io.github.lyne324.mapscript.MapScript.LOGGER.error("Command failed to execute MapScript script {}",
                    scriptAndArgs, error);
            String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            source.sendFailure(Component.literal("MapScript failed: " + message));
            return 0;
        }
    }

    private static int debug(CommandSourceStack source) {
        var state = io.github.lyne324.mapscript.MapScript.STATE;
        String message = "MapScript state: icons=" + state.icons.size()
                + ", shapes=" + state.shapes.size()
                + ", entityRules=" + state.entityRules.size();
        io.github.lyne324.mapscript.MapScript.LOGGER.info("{} (requested by {})", message, source.getTextName());
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int reset(CommandSourceStack source) {
        io.github.lyne324.mapscript.MapScript.STATE.reset();
        io.github.lyne324.mapscript.MapScript.STATE.syncNow(source.getServer());
        source.sendSuccess(() -> Component.literal("MapScript state reset"), true);
        return 1;
    }
}
