package io.github.lyne324.mapscript.script;

import io.github.lyne324.mapscript.MapScript;
import io.github.lyne324.mapscript.MapState;
import io.github.lyne324.mapscript.network.MapVisibilityPolicy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.DebugLib;
import org.luaj.vm2.lib.VarArgFunction;
import org.luaj.vm2.lib.jse.JsePlatform;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class LuaScriptEngine {
    private static final long SCRIPT_MAX_INSTRUCTIONS = 1_000_000L;
    private static final long CALLBACK_MAX_INSTRUCTIONS = 250_000L;
    private static final long SCRIPT_TIMEOUT_NANOS = 75_000_000L;
    private static final long CALLBACK_TIMEOUT_NANOS = 25_000_000L;
    private static final ThreadLocal<ExecutionBudget> ACTIVE_BUDGET = new ThreadLocal<>();

    static {
        MapScript.LOGGER.info("MapScript LuaScriptEngine class initialized");
    }

    private LuaScriptEngine() {}

    public static void run(MinecraftServer server, String scriptId, List<String> args) throws IOException {
        MapScript.LOGGER.info("LuaScriptEngine.run entered for '{}' (args={})", scriptId, args);
        ResourceLocation location = scriptId.contains(":")
                ? ResourceLocation.tryParse(scriptId)
                : new ResourceLocation(MapScript.MOD_ID, scriptId);
        MapScript.LOGGER.info("Parsed MapScript script id '{}' as {}", scriptId, location);
        if (location == null) {
            throw new IOException("Invalid script id: " + scriptId);
        }
        ResourceLocation resourceId = new ResourceLocation(
                location.getNamespace(), "minimap_scripts/" + location.getPath() + ".lua");
        MapScript.LOGGER.info("Resolving MapScript Lua script {} as resource {}", scriptId, resourceId);
        var resource = server.getResourceManager().getResource(resourceId)
                .orElseThrow(() -> new IOException("Script not found: " + resourceId
                        + " (expected data/<namespace>/minimap_scripts/<id>.lua)"));
        MapScript.LOGGER.info("Loading MapScript Lua script {} from {}", scriptId, resourceId);
        MapScript.LOGGER.info("Loading MapScript Lua script {} (args={})", location, args);

        Globals globals = JsePlatform.standardGlobals();
        globals.load(new ExecutionGuardDebugLib());
        globals.set("io", LuaValue.NIL);
        globals.set("os", LuaValue.NIL);
        globals.set("debug", LuaValue.NIL);
        globals.set("package", LuaValue.NIL);
        globals.set("require", LuaValue.NIL);
        globals.set("dofile", LuaValue.NIL);
        globals.set("loadfile", LuaValue.NIL);
        MapState.ScriptCallbacks callbacks = new MapState.ScriptCallbacks();
        globals.set("Minimap", api(server, args, callbacks));
        LuaValue chunk;
        try (InputStreamReader reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
            chunk = globals.load(reader, location.toString());
            runWithBudget("script " + location, SCRIPT_MAX_INSTRUCTIONS, SCRIPT_TIMEOUT_NANOS, chunk::call);
            MapScript.STATE.replaceScriptCallbacks(location.toString(), callbacks);
            MapScript.LOGGER.info("Lua script {} completed (icons={}, shapes={}, entityRules={})",
                    scriptId, MapScript.STATE.icons.size(), MapScript.STATE.shapes.size(),
                    MapScript.STATE.entityRules.size());
            MapScript.LOGGER.info("Executed MapScript Lua script {} (icons={}, shapes={})",
                    location, MapScript.STATE.icons.size(), MapScript.STATE.shapes.size());
        } catch (LuaError error) {
            MapScript.LOGGER.error("Lua execution failed for {}", location, error);
            throw new IOException("Lua error in " + location + ": " + error.getMessage(), error);
        }
    }

    private static LuaTable api(MinecraftServer server, List<String> args, MapState.ScriptCallbacks callbacks) {
        LuaTable api = new LuaTable();
        LuaTable scriptArgs = new LuaTable();
        for (int i = 0; i < args.size(); i++) {
            scriptArgs.set(i + 1, LuaValue.valueOf(args.get(i)));
        }
        api.set("args", scriptArgs);
        api.set("getArg", new GetArgumentFunction(scriptArgs));
        api.set("setIcon", new SetIconFunction());
        api.set("removeIcon", new RemoveIconFunction());
        api.set("drawShape", new DrawShapeFunction(server));
        api.set("removeShape", new RemoveShapeFunction());
        api.set("setRotationMode", new SetRotationFunction());
        api.set("setTitle", new SetTitleFunction());
        api.set("setOffset", new SetOffsetFunction());
        api.set("setOverviewMap", new SetOverviewMapFunction());
        api.set("setOverviewBounds", new SetOverviewBoundsFunction());
        api.set("setEntityVisibility", new SetEntityVisibilityFunction(server));
        api.set("setVisibilityPolicy", new SetVisibilityPolicyFunction());
        api.set("setPlayerTracking", new SetPlayerTrackingFunction());
        api.set("reset", new ResetFunction());
        api.set("onTick", new OnTickFunction(callbacks));
        api.set("onMapClick", new OnMapClickFunction(callbacks));
        api.set("onMapClickFunction", new OnMapClickFunctionFunction(server, callbacks));
        api.set("onMapHover", new OnMapHoverFunction(callbacks));
        api.set("onMapHoverFunction", new OnMapHoverFunctionFunction(server, callbacks));
        api.set("onPlayerEvent", new OnPlayerEventFunction(server, callbacks));
        return api;
    }

    private static final class GetArgumentFunction extends VarArgFunction {
        private final LuaTable args;
        private GetArgumentFunction(LuaTable args) { this.args = args; }

        @Override public Varargs invoke(Varargs values) {
            int index = values.arg(1).checkint();
            if (index < 1) {
                throw new LuaError("Minimap.getArg index must be at least 1");
            }
            return args.get(index);
        }
    }

    private static String scope(LuaValue opts) {
        return opts.istable() ? opts.get("visibleTo").optjstring("") : "";
    }

    private static int parseColor(LuaValue value) {
        try {
            if (value.isnumber()) {
                int color = value.checkint();
                if (color < 0 || color > 0xFFFFFF) {
                    throw new LuaError("Color must be between 0 and 16777215");
                }
                return color;
            }
            String text = value.checkjstring();
            String hex = text.startsWith("#") ? text.substring(1) : text;
            if (hex.length() != 6) {
                throw new LuaError("Color must use #RRGGBB format");
            }
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException error) {
            throw new LuaError("Color must use #RRGGBB format");
        }
    }

    private static final class SetIconFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            String id = args.arg(1).checkjstring();
            double x = args.arg(2).checkdouble();
            double z = args.arg(3).checkdouble();
            String key = args.arg(4).checkjstring();
            LuaValue opts = args.arg(5);
            float scale = (float) (opts.istable() ? opts.get("scale").optdouble(1.0) : 1.0);
            float rotation = (float) (opts.istable() ? opts.get("rotation").optdouble(0.0) : 0.0);
            float alpha = (float) (opts.istable() ? opts.get("alpha").optdouble(1.0) : 1.0);
            if (!Float.isFinite(scale) || scale < 0.01f || scale > 8.0f
                    || !Float.isFinite(rotation) || Math.abs(rotation) > 36000.0f
                    || !Float.isFinite(alpha) || alpha < 0.0f || alpha > 1.0f) {
                throw new LuaError("Icon scale, rotation, or alpha is out of range");
            }
            String visibleTo = scope(opts);
            String texture = opts.istable() ? opts.get("texture").optjstring("") : "";
            if (!texture.isEmpty() && (texture.length() > 256 || !texture.contains(":")
                    || ResourceLocation.tryParse(texture) == null)) {
                throw new LuaError("Icon texture must be a valid namespaced resource location");
            }
            int color = opts.istable() && !opts.get("color").isnil()
                    ? parseColor(opts.get("color")) : -1;
            MapState.Icon icon = new MapState.Icon(id, x, z, key, scale, rotation,
                    visibleTo, texture, color, alpha);
            if (MapScript.STATE.putIcon(icon)) {
                MapScript.LOGGER.debug("Lua setIcon id={} x={} z={} key={} scope={}", id, x, z, key, visibleTo);
            }
            return LuaValue.NIL;
        }
    }

    private static final class RemoveIconFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            MapScript.STATE.removeIcon(args.arg(1).checkjstring());
            return LuaValue.NIL;
        }
    }

    private static final class DrawShapeFunction extends VarArgFunction {
        private final MinecraftServer server;
        private DrawShapeFunction(MinecraftServer server) { this.server = server; }

        @Override public Varargs invoke(Varargs args) {
            String id = args.arg(1).checkjstring();
            String type = args.arg(2).checkjstring();
            LuaValue pointsValue = args.arg(3).checktable();
            LuaValue style = args.arg(4);
            List<MapState.Point> points = new ArrayList<>();
            for (int i = 1; !pointsValue.get(i).isnil(); i++) {
                LuaValue point = pointsValue.get(i).checktable();
                points.add(new MapState.Point(point.get("x").checkdouble(), point.get("z").checkdouble()));
            }
            int color = style.istable() && !style.get("color").isnil()
                    ? parseColor(style.get("color")) : 0xFFFFFF;
            float alpha = (float) (style.istable() ? style.get("fillAlpha").optdouble(0.3) : 0.3);
            float lineAlpha = (float) (style.istable() ? style.get("lineAlpha").optdouble(alpha) : alpha);
            float width = (float) (style.istable() ? style.get("lineWidth").optdouble(2.0) : 2.0);
            String visibleTo = scope(style);
            MapState.Shape shape = new MapState.Shape(id, type, List.copyOf(points),
                    color, alpha, lineAlpha, width, visibleTo);
            boolean changed;
            if (style.istable() && !style.get("ttlTicks").isnil()) {
                double ttl = style.get("ttlTicks").checkdouble();
                if (ttl != Math.rint(ttl) || ttl < 1 || ttl > 72000) {
                    throw new LuaError("Shape ttlTicks must be an integer between 1 and 72000");
                }
                changed = MapScript.STATE.putTimedShape(shape, (long) ttl, server.getTickCount());
            } else {
                changed = MapScript.STATE.putShape(shape);
            }
            if (changed) {
                MapScript.LOGGER.debug("Lua drawShape id={} type={} points={} scope={}",
                        id, type, points.size(), visibleTo);
            }
            return LuaValue.NIL;
        }

    }

    private static final class RemoveShapeFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            MapScript.STATE.removeShape(args.arg(1).checkjstring());
            return LuaValue.NIL;
        }
    }

    private static final class SetRotationFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            String mode = args.arg(2).checkjstring().toLowerCase(Locale.ROOT);
            float fixedRotation = MapScript.STATE.fixedRotation;
            if (args.narg() >= 3 && args.arg(3).isnumber()) {
                fixedRotation = (float) args.arg(3).checkdouble();
            }
            if (!MapScript.STATE.rotationMode.equals(mode) || MapScript.STATE.fixedRotation != fixedRotation) {
                MapScript.STATE.rotationMode = mode;
                MapScript.STATE.fixedRotation = fixedRotation;
                MapScript.STATE.markDirty();
            }
            return LuaValue.NIL;
        }
    }

    private static final class SetTitleFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            String titleJson = "";
            if (args.narg() >= 2 && !args.arg(2).isnil()) {
                String title = args.arg(2).checkjstring();
                if (!title.isBlank()) {
                    if (title.stripLeading().startsWith("{")) {
                        try {
                            var component = net.minecraft.network.chat.Component.Serializer.fromJson(title);
                            if (component == null) {
                                throw new IllegalArgumentException("empty component");
                            }
                            titleJson = net.minecraft.network.chat.Component.Serializer.toJson(component);
                        } catch (RuntimeException exception) {
                            throw new LuaError("Invalid title text component JSON: " + exception.getMessage());
                        }
                    } else {
                        titleJson = net.minecraft.network.chat.Component.Serializer.toJson(
                                net.minecraft.network.chat.Component.literal(title));
                    }
                }
            }
            if (titleJson.length() > 4096) {
                throw new LuaError("Title text component JSON is too long (max 4096 characters)");
            }
            if (!MapScript.STATE.titleJson.equals(titleJson)) {
                MapScript.STATE.titleJson = titleJson;
                MapScript.STATE.markDirty();
            }
            return LuaValue.NIL;
        }
    }

    private static final class SetOffsetFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            double offsetX = args.arg(2).checkdouble();
            double offsetZ = args.arg(3).checkdouble();
            if (MapScript.STATE.offsetX != offsetX || MapScript.STATE.offsetZ != offsetZ) {
                MapScript.STATE.offsetX = offsetX;
                MapScript.STATE.offsetZ = offsetZ;
                MapScript.STATE.markDirty();
            }
            return LuaValue.NIL;
        }
    }

    private static final class SetOverviewBoundsFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            double minX = args.arg(1).checkdouble();
            double maxX = args.arg(2).checkdouble();
            double minZ = args.arg(3).checkdouble();
            double maxZ = args.arg(4).checkdouble();
            if (!Double.isFinite(minX) || !Double.isFinite(maxX)
                    || !Double.isFinite(minZ) || !Double.isFinite(maxZ)
                    || maxX <= minX || maxZ <= minZ) {
                throw new LuaError("Overview bounds must be finite and max must be greater than min");
            }
            if (!MapScript.STATE.overviewBoundsOverridden
                    || MapScript.STATE.overviewMinX != minX || MapScript.STATE.overviewMaxX != maxX
                    || MapScript.STATE.overviewMinZ != minZ || MapScript.STATE.overviewMaxZ != maxZ) {
                MapScript.STATE.overviewMinX = minX;
                MapScript.STATE.overviewMaxX = maxX;
                MapScript.STATE.overviewMinZ = minZ;
                MapScript.STATE.overviewMaxZ = maxZ;
                MapScript.STATE.overviewBoundsOverridden = true;
                MapScript.STATE.markDirty();
            }
            return LuaValue.NIL;
        }
    }

    private static final class SetOverviewMapFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            String mapId = args.arg(1).checkjstring();
            if (!MapState.isValidOverviewMapId(mapId)) {
                throw new LuaError("Overview map id must use 1-64 lowercase letters, digits, '_' or '-'");
            }
            if (!MapScript.STATE.overviewMapId.equals(mapId) || MapScript.STATE.overviewBoundsOverridden) {
                MapScript.STATE.overviewMapId = mapId;
                MapScript.STATE.overviewBoundsOverridden = false;
                MapScript.STATE.markDirty();
            }
            return LuaValue.NIL;
        }
    }

    private static final class ResetFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            MapScript.STATE.reset();
            return LuaValue.NIL;
        }
    }

    private static final class SetEntityVisibilityFunction extends VarArgFunction {
        private final MinecraftServer server;
        private SetEntityVisibilityFunction(MinecraftServer server) { this.server = server; }

        @Override public Varargs invoke(Varargs args) {
            String target = args.arg(1).checkjstring();
            boolean visible = args.arg(2).checkboolean();
            String icon = args.narg() >= 3 && !args.arg(3).isnil() ? args.arg(3).checkjstring() : "";
            MapState.EntityRule rule = new MapState.EntityRule(target, visible, icon, "");
            if (!rule.equals(MapScript.STATE.entityRules.put(target, rule))) {
                MapScript.STATE.markDirty();
            }
            return LuaValue.NIL;
        }
    }

    private static final class SetVisibilityPolicyFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            String policyId = args.arg(1).checkjstring();
            try {
                MapVisibilityPolicy policy = MapVisibilityPolicy.fromId(policyId);
                if (MapScript.STATE.visibilityPolicy != policy) {
                    MapScript.STATE.visibilityPolicy = policy;
                    MapScript.STATE.markDirty();
                }
            } catch (IllegalArgumentException error) {
                throw new LuaError(error.getMessage());
            }
            return LuaValue.NIL;
        }
    }

    private static final class SetPlayerTrackingFunction extends VarArgFunction {
        @Override public Varargs invoke(Varargs args) {
            LuaValue value = args.arg(1);
            if (value.isboolean()) {
                MapScript.STATE.setPlayerMarkersEnabled(value.checkboolean());
            } else {
                switch (value.checkjstring()) {
                    case "all" -> MapScript.STATE.setPlayerMarkerMode(MapState.PlayerMarkerMode.ALL);
                    case "team" -> MapScript.STATE.setPlayerMarkerMode(MapState.PlayerMarkerMode.TEAM);
                    case "off" -> MapScript.STATE.setPlayerMarkerMode(MapState.PlayerMarkerMode.OFF);
                    default -> throw new LuaError(
                            "setPlayerTracking expects a boolean or \"all\", \"team\", \"off\"");
                }
            }
            return LuaValue.NIL;
        }
    }

    private static final class OnTickFunction extends VarArgFunction {
        private final MapState.ScriptCallbacks callbacks;
        private OnTickFunction(MapState.ScriptCallbacks callbacks) { this.callbacks = callbacks; }

        @Override public Varargs invoke(Varargs args) {
            LuaValue callback = args.arg(1).checkfunction();
            callbacks.addTickCallback(ignored -> {
                try {
                    runWithBudget("onTick callback", CALLBACK_MAX_INSTRUCTIONS, CALLBACK_TIMEOUT_NANOS, callback::call);
                } catch (LuaError error) {
                    MapScript.LOGGER.error("Lua onTick callback failed", error);
                }
            });
            return LuaValue.NIL;
        }
    }

    private static final class OnMapClickFunction extends VarArgFunction {
        private final MapState.ScriptCallbacks callbacks;
        private OnMapClickFunction(MapState.ScriptCallbacks callbacks) { this.callbacks = callbacks; }

        @Override public Varargs invoke(Varargs args) {
            LuaValue callback = args.arg(1).checkfunction();
            callbacks.addMapClickCallback(event -> {
                try {
                    LuaTable table = new LuaTable();
                    table.set("x", LuaValue.valueOf(event.x()));
                    table.set("z", LuaValue.valueOf(event.z()));
                    table.set("button", LuaValue.valueOf(event.button()));
                    table.set("playerName", LuaValue.valueOf(event.playerName()));
                    table.set("playerUuid", LuaValue.valueOf(event.playerUuid().toString()));
                    table.set("playerTeam", LuaValue.valueOf(event.playerTeam()));
                    table.set("expanded", LuaValue.valueOf(event.expanded()));
                    runWithBudget("onMapClick callback", CALLBACK_MAX_INSTRUCTIONS, CALLBACK_TIMEOUT_NANOS,
                            () -> callback.call(table));
                } catch (LuaError error) {
                    MapScript.LOGGER.error("Lua onMapClick callback failed", error);
                }
            });
            return LuaValue.NIL;
        }
    }

    private static final class OnMapClickFunctionFunction extends VarArgFunction {
        private static final ResourceLocation CLICK_STORAGE = new ResourceLocation(MapScript.MOD_ID, "map_click");
        private final MinecraftServer server;
        private final MapState.ScriptCallbacks callbacks;

        private OnMapClickFunctionFunction(MinecraftServer server, MapState.ScriptCallbacks callbacks) {
            this.server = server;
            this.callbacks = callbacks;
        }

        @Override public Varargs invoke(Varargs args) {
            String functionName = args.arg(1).checkjstring();
            ResourceLocation functionId = ResourceLocation.tryParse(functionName);
            if (functionId == null) {
                throw new LuaError("Map click function must be a valid namespaced function id");
            }
            if (server.getFunctions().get(functionId).isEmpty()) {
                throw new LuaError("Map click function not found: " + functionId);
            }
            callbacks.addMapClickCallback(event -> {
                var function = server.getFunctions().get(functionId);
                if (function.isEmpty()) {
                    MapScript.LOGGER.error("Map click function disappeared after registration: {}", functionId);
                    return;
                }
                CompoundTag click = new CompoundTag();
                click.putDouble("x", event.x());
                click.putDouble("z", event.z());
                click.putInt("button", event.button());
                click.putString("playerName", event.playerName());
                click.putString("playerUuid", event.playerUuid().toString());
                click.putString("playerTeam", event.playerTeam());
                click.putBoolean("expanded", event.expanded());
                server.getCommandStorage().set(CLICK_STORAGE, click);
                server.getFunctions().execute(function.get(), server.createCommandSourceStack().withPermission(2));
            });
            return LuaValue.NIL;
        }
    }

    private static final class OnMapHoverFunction extends VarArgFunction {
        private final MapState.ScriptCallbacks callbacks;
        private OnMapHoverFunction(MapState.ScriptCallbacks callbacks) { this.callbacks = callbacks; }

        @Override public Varargs invoke(Varargs args) {
            LuaValue callback = args.arg(1).checkfunction();
            callbacks.addMapHoverCallback(event -> {
                try {
                    LuaTable table = new LuaTable();
                    table.set("x", LuaValue.valueOf(event.x()));
                    table.set("z", LuaValue.valueOf(event.z()));
                    table.set("playerName", LuaValue.valueOf(event.playerName()));
                    table.set("playerUuid", LuaValue.valueOf(event.playerUuid().toString()));
                    table.set("playerTeam", LuaValue.valueOf(event.playerTeam()));
                    table.set("expanded", LuaValue.valueOf(event.expanded()));
                    runWithBudget("onMapHover callback", CALLBACK_MAX_INSTRUCTIONS, CALLBACK_TIMEOUT_NANOS,
                            () -> callback.call(table));
                } catch (LuaError error) {
                    MapScript.LOGGER.error("Lua onMapHover callback failed", error);
                }
            });
            return LuaValue.NIL;
        }
    }

    private static final class OnMapHoverFunctionFunction extends VarArgFunction {
        private static final ResourceLocation HOVER_STORAGE = new ResourceLocation(MapScript.MOD_ID, "map_hover");
        private final MinecraftServer server;
        private final MapState.ScriptCallbacks callbacks;

        private OnMapHoverFunctionFunction(MinecraftServer server, MapState.ScriptCallbacks callbacks) {
            this.server = server;
            this.callbacks = callbacks;
        }

        @Override public Varargs invoke(Varargs args) {
            String functionName = args.arg(1).checkjstring();
            ResourceLocation functionId = ResourceLocation.tryParse(functionName);
            if (functionId == null) {
                throw new LuaError("Map hover function must be a valid namespaced function id");
            }
            if (server.getFunctions().get(functionId).isEmpty()) {
                throw new LuaError("Map hover function not found: " + functionId);
            }
            callbacks.addMapHoverCallback(event -> {
                var function = server.getFunctions().get(functionId);
                if (function.isEmpty()) {
                    MapScript.LOGGER.error("Map hover function disappeared after registration: {}", functionId);
                    return;
                }
                CompoundTag hover = new CompoundTag();
                hover.putDouble("x", event.x());
                hover.putDouble("z", event.z());
                hover.putString("playerName", event.playerName());
                hover.putString("playerUuid", event.playerUuid().toString());
                hover.putString("playerTeam", event.playerTeam());
                hover.putBoolean("expanded", event.expanded());
                server.getCommandStorage().set(HOVER_STORAGE, hover);
                server.getFunctions().execute(function.get(), server.createCommandSourceStack().withPermission(2));
            });
            return LuaValue.NIL;
        }
    }

    private static final class OnPlayerEventFunction extends VarArgFunction {
        private static final ResourceLocation EVENT_STORAGE = new ResourceLocation(MapScript.MOD_ID, "player_event");
        private static final Set<String> EVENT_TYPES = Set.of(
                "player_join", "player_leave", "player_death", "player_respawn", "player_dimension_change");
        private final MinecraftServer server;
        private final MapState.ScriptCallbacks callbacks;

        private OnPlayerEventFunction(MinecraftServer server, MapState.ScriptCallbacks callbacks) {
            this.server = server;
            this.callbacks = callbacks;
        }

        @Override public Varargs invoke(Varargs args) {
            String eventType = args.arg(1).checkjstring();
            if (!EVENT_TYPES.contains(eventType)) {
                throw new LuaError("Unsupported player event: " + eventType);
            }
            ResourceLocation functionId = ResourceLocation.tryParse(args.arg(2).checkjstring());
            if (functionId == null || server.getFunctions().get(functionId).isEmpty()) {
                throw new LuaError("Player event function not found or invalid: " + args.arg(2).tojstring());
            }
            callbacks.addGameEventCallback(eventType, event -> {
                var function = server.getFunctions().get(functionId);
                if (function.isEmpty()) {
                    MapScript.LOGGER.error("Player event function disappeared after registration: {}", functionId);
                    return;
                }
                CompoundTag data = new CompoundTag();
                data.putString("event", event.type());
                data.putString("playerName", event.playerName());
                data.putString("playerUuid", event.playerUuid().toString());
                data.putString("playerTeam", event.playerTeam());
                data.putString("dimension", event.dimension());
                data.putDouble("x", event.x());
                data.putDouble("y", event.y());
                data.putDouble("z", event.z());
                data.putString("fromDimension", event.fromDimension());
                data.putString("toDimension", event.toDimension());
                server.getCommandStorage().set(EVENT_STORAGE, data);
                server.getFunctions().execute(function.get(), server.createCommandSourceStack().withPermission(2));
            });
            return LuaValue.NIL;
        }
    }

    @FunctionalInterface
    private interface LuaInvocation {
        void run();
    }

    private static void runWithBudget(String context, long maxInstructions, long timeoutNanos, LuaInvocation invocation) {
        ExecutionBudget previous = ACTIVE_BUDGET.get();
        ACTIVE_BUDGET.set(new ExecutionBudget(context, maxInstructions, System.nanoTime() + timeoutNanos));
        try {
            invocation.run();
        } finally {
            if (previous == null) {
                ACTIVE_BUDGET.remove();
            } else {
                ACTIVE_BUDGET.set(previous);
            }
        }
    }

    private static final class ExecutionGuardDebugLib extends DebugLib {
        @Override
        public void onInstruction(int pc, Varargs v, int top) {
            super.onInstruction(pc, v, top);
            ExecutionBudget budget = ACTIVE_BUDGET.get();
            if (budget == null) {
                return;
            }
            budget.instructions++;
            if (budget.instructions > budget.maxInstructions) {
                throw new LuaError("MapScript Lua instruction limit exceeded in " + budget.context
                        + " (" + budget.maxInstructions + " instructions)");
            }
            if (System.nanoTime() > budget.deadlineNanos) {
                throw new LuaError("MapScript Lua execution timed out in " + budget.context);
            }
        }
    }

    private static final class ExecutionBudget {
        private final String context;
        private final long maxInstructions;
        private final long deadlineNanos;
        private long instructions;

        private ExecutionBudget(String context, long maxInstructions, long deadlineNanos) {
            this.context = context;
            this.maxInstructions = maxInstructions;
            this.deadlineNanos = deadlineNanos;
        }
    }
}
