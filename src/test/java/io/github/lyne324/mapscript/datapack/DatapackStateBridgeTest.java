package io.github.lyne324.mapscript.datapack;

import io.github.lyne324.mapscript.MapState;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatapackStateBridgeTest {
    @Test
    void appliesAndRemovesAnIconEvent() {
        MapState state = new MapState();
        CompoundTag event = new CompoundTag();
        event.putString("op", "icon_set");
        event.putString("id", "ally_1");
        event.putDouble("x", 12.5);
        event.putDouble("z", -8.0);
        event.putString("key", "ally");
        event.putString("visibleTo", "team:red");

        DatapackStateBridge.applyEvent(state, null, event);

        assertEquals(new MapState.Icon("ally_1", 12.5, -8.0, "ally",
                1.0f, 0.0f, "team:red"), state.icons.get("ally_1"));

        CompoundTag remove = new CompoundTag();
        remove.putString("op", "icon_remove");
        remove.putString("id", "ally_1");
        DatapackStateBridge.applyEvent(state, null, remove);
        assertEquals(false, state.icons.containsKey("ally_1"));
    }

    @Test
    void rejectsInvalidEventsWithoutChangingState() {
        MapState state = new MapState();
        CompoundTag event = new CompoundTag();
        event.putString("op", "icon_set");
        event.putString("id", "invalid");
        event.putDouble("x", Double.NaN);
        event.putDouble("z", 0);

        assertThrows(IllegalArgumentException.class,
                () -> DatapackStateBridge.applyEvent(state, null, event));
        assertEquals(false, state.icons.containsKey("invalid"));
    }

    @Test
    void rejectsNonIntegerShapeColors() {
        MapState state = new MapState();
        CompoundTag pointA = new CompoundTag();
        pointA.putDouble("x", 0);
        pointA.putDouble("z", 0);
        CompoundTag pointB = new CompoundTag();
        pointB.putDouble("x", 1);
        pointB.putDouble("z", 1);
        net.minecraft.nbt.ListTag points = new net.minecraft.nbt.ListTag();
        points.add(pointA);
        points.add(pointB);

        CompoundTag event = new CompoundTag();
        event.putString("op", "shape_set");
        event.putString("id", "line");
        event.putString("type", "line");
        event.put("points", points);
        event.putDouble("color", 12.5);

        assertThrows(IllegalArgumentException.class,
                () -> DatapackStateBridge.applyEvent(state, null, event));
        assertEquals(false, state.shapes.containsKey("line"));
    }

    @Test
    void appliesAbilityIconRenderingAttributes() {
        MapState state = new MapState();
        CompoundTag event = new CompoundTag();
        event.putString("op", "icon_set");
        event.putString("id", "ability");
        event.putDouble("x", 12);
        event.putDouble("z", -8);
        event.putString("key", "ability");
        event.putString("texture", "mapscript:textures/minimap/arena_blue.png");
        event.putInt("color", 0x66CCFF);
        event.putFloat("alpha", 0.65f);
        event.putFloat("scale", 1.5f);
        event.putFloat("rotation", 35);
        event.putString("visibleTo", "team:blue");

        DatapackStateBridge.applyEvent(state, null, event);

        assertEquals(new MapState.Icon("ability", 12, -8, "ability", 1.5f, 35,
                "team:blue", "mapscript:textures/minimap/arena_blue.png", 0x66CCFF, 0.65f),
                state.icons.get("ability"));
    }

    @Test
    void rejectsMalformedIconTextureAndAlpha() {
        MapState state = new MapState();
        CompoundTag event = new CompoundTag();
        event.putString("op", "icon_set");
        event.putString("id", "invalid");
        event.putDouble("x", 0);
        event.putDouble("z", 0);
        event.putString("texture", "not-a-resource-location");
        event.putFloat("alpha", 1.5f);

        assertThrows(IllegalArgumentException.class,
                () -> DatapackStateBridge.applyEvent(state, null, event));
        assertEquals(false, state.icons.containsKey("invalid"));

        event.putString("texture", "mapscript:textures/minimap/arena_blue.png");
        event.putFloat("alpha", Float.NaN);
        assertThrows(IllegalArgumentException.class,
                () -> DatapackStateBridge.applyEvent(state, null, event));
    }
}
