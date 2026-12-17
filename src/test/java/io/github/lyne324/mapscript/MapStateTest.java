package io.github.lyne324.mapscript;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MapStateTest {
    @Test
    void recipientSnapshotsExcludeUnauthorizedCoordinatesAndRules() {
        MapState state = new MapState();
        UUID bluePlayer = UUID.randomUUID();
        UUID redPlayer = UUID.randomUUID();
        MapState.Icon blueIcon = new MapState.Icon("blue-sighting", 120, -40, "enemy",
                1, 0, "team:blue");
        MapState.Icon redIcon = new MapState.Icon("red-sighting", -80, 90, "enemy",
                1, 0, "team:red");
        MapState.Icon privateIcon = new MapState.Icon("private-ping", 5, 6, "ally",
                1, 0, "player:" + bluePlayer);
        state.putIcon(blueIcon);
        state.putIcon(redIcon);
        state.putIcon(privateIcon);
        state.shapes.put("blue-zone", new MapState.Shape("blue-zone", "circle",
                java.util.List.of(new MapState.Point(120, -40), new MapState.Point(130, -40)),
                0xFF0000, 0.3f, 1, "team:blue"));
        state.entityRules.put("blue-rule",
                new MapState.EntityRule("blue-enemy", true, "enemy", "team:blue"));
        state.entityRules.put("red-rule",
                new MapState.EntityRule("red-enemy", false, "", "team:red"));

        assertEquals(java.util.List.of(blueIcon, privateIcon),
                state.visibleIconsFor(bluePlayer, "Blue", "blue"));
        assertEquals(java.util.List.of(redIcon),
                state.visibleIconsFor(redPlayer, "Red", "red"));
        assertEquals(java.util.List.of(), state.visibleIconsFor(UUID.randomUUID(), "Green", "green"));
        assertEquals(java.util.List.of("blue-zone"), state.visibleShapesFor(bluePlayer, "Blue", "blue")
                .stream().map(MapState.Shape::id).toList());
        assertEquals(java.util.List.of("blue-enemy"),
                state.visibleEntityRulesFor(bluePlayer, "Blue", "blue")
                        .stream().map(MapState.EntityRule::target).toList());
        assertEquals(java.util.List.of("red-enemy"),
                state.visibleEntityRulesFor(redPlayer, "Red", "red")
                        .stream().map(MapState.EntityRule::target).toList());
    }

    @Test
    void minimapVisibilityIsScopedToEachPlayerAndRemovedOnLogout() {
        MapState state = new MapState();
        UUID hiddenPlayer = UUID.randomUUID();
        UUID visiblePlayer = UUID.randomUUID();

        assertEquals(true, state.setMinimapVisible(hiddenPlayer, false));
        assertEquals(false, state.isMinimapVisible(hiddenPlayer));
        assertEquals(true, state.isMinimapVisible(visiblePlayer));

        state.removePlayer(hiddenPlayer);
        assertEquals(true, state.isMinimapVisible(hiddenPlayer));
    }

    @Test
    void timedIconsExpireAtTheirTickDeadlineAndCanBeRefreshed() {
        MapState state = new MapState();
        MapState.Icon icon = new MapState.Icon("smoke", 10, 20, "smoke", 1, 0, "team:blue");

        state.putTimedIcon(icon, 20, 100);
        assertEquals(0, state.expireTimedIcons(119));
        assertEquals(1, state.expireTimedIcons(120));
        assertEquals(false, state.icons.containsKey("smoke"));

        state.putTimedIcon(icon, 20, 200);
        state.putTimedIcon(icon, 40, 210);
        assertEquals(0, state.expireTimedIcons(239));
        assertEquals(1, state.expireTimedIcons(250));

        state.putTimedIcon(icon, 20, 300);
        state.putIcon(icon);
        assertEquals(0, state.expireTimedIcons(320));
        assertEquals(true, state.icons.containsKey("smoke"));
    }

    @Test
    void callbacksAddedWhileRunningTakeEffectOnTheNextDispatch() {
        MapState state = new MapState();
        AtomicInteger calls = new AtomicInteger();
        state.addTickCallback(server -> {
            calls.incrementAndGet();
            state.addTickCallback(ignored -> calls.addAndGet(10));
        });

        state.runCallbacks(null);
        assertEquals(1, calls.get());

        state.runCallbacks(null);
        assertEquals(12, calls.get());
    }

    @Test
    void clearingScriptCallbacksRemovesTickAndClickCallbacks() {
        MapState state = new MapState();
        AtomicInteger calls = new AtomicInteger();
        state.addTickCallback(server -> calls.incrementAndGet());
        state.addMapClickCallback(event -> calls.incrementAndGet());

        state.clearScriptCallbacks();
        state.runCallbacks(null);
        state.dispatchMapClick(new MapState.MapClickEvent(0, 0, 0, "player", UUID.randomUUID(), "blue", true));

        assertEquals(0, calls.get());
    }

    @Test
    void replacingOneScriptsCallbacksPreservesOtherScripts() {
        MapState state = new MapState();
        AtomicInteger firstCalls = new AtomicInteger();
        AtomicInteger secondCalls = new AtomicInteger();
        MapState.ScriptCallbacks first = new MapState.ScriptCallbacks();
        first.addTickCallback(server -> firstCalls.incrementAndGet());
        MapState.ScriptCallbacks second = new MapState.ScriptCallbacks();
        second.addTickCallback(server -> secondCalls.incrementAndGet());

        state.replaceScriptCallbacks("mapscript:first", first);
        state.replaceScriptCallbacks("mapscript:second", second);
        state.replaceScriptCallbacks("mapscript:first", new MapState.ScriptCallbacks());
        state.runCallbacks(null);

        assertEquals(0, firstCalls.get());
        assertEquals(1, secondCalls.get());
    }

    @Test
    void dispatchesRegisteredPlayerEventsWithoutMixingEventTypes() {
        MapState state = new MapState();
        AtomicInteger joins = new AtomicInteger();
        AtomicInteger deaths = new AtomicInteger();
        MapState.ScriptCallbacks callbacks = new MapState.ScriptCallbacks();
        callbacks.addGameEventCallback("player_join", event -> joins.incrementAndGet());
        callbacks.addGameEventCallback("player_death", event -> deaths.incrementAndGet());
        state.replaceScriptCallbacks("mapscript:events", callbacks);

        MapState.GameEvent join = new MapState.GameEvent("player_join", "Test",
                UUID.randomUUID(), "blue", "minecraft:overworld", 1, 2, 3, "", "");
        state.dispatchGameEvent(join);

        assertEquals(1, joins.get());
        assertEquals(0, deaths.get());
    }

}
