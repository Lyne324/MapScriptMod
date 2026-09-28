package io.github.lyne324.mapscript.script;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;

public final class ScriptCommand {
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
                        .executes(context -> debug(context.getSource())));
        dispatcher.register(minimap);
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
}
