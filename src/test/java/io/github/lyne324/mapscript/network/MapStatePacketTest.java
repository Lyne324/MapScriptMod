package io.github.lyne324.mapscript.network;

import io.netty.buffer.Unpooled;
import io.netty.util.ReferenceCountUtil;
import io.github.lyne324.mapscript.MapState;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MapStatePacketTest {
    @Test
    void roundTripsAnEmptyPacket() {
        MapStatePacket packet = new MapStatePacket(
                List.of(), List.of(), List.of(), "north_up", 0, 0, 0,
                -128, 128, -128, 128, "default", false, MapVisibilityPolicy.CLIENT, true, MapState.PlayerMarkerMode.ALL, "");

        MapStatePacket decoded = roundTrip(packet);

        assertEquals(List.of(), decoded.icons);
        assertEquals(List.of(), decoded.shapes);
        assertEquals(List.of(), decoded.entityRules);
        assertEquals("default", decoded.overviewMapId);
        assertEquals(MapVisibilityPolicy.CLIENT, decoded.visibilityPolicy);
        assertEquals(true, decoded.minimapVisible);
        assertEquals(MapState.PlayerMarkerMode.ALL, decoded.playerMarkerMode);
    }

    @Test
    void roundTripsMixedStateAndServerVisibilityPolicy() {
        List<MapState.Icon> icons = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            icons.add(new MapState.Icon("icon-" + i, i * 1.5, -i, "ally",
                    1.25f, 15, "team:blue"));
        }
        icons.set(0, new MapState.Icon("icon-0", 0, 0, "ability",
                1.25f, 35, "team:blue",
                "mapscript:textures/minimap/arena_blue.png", 0x66CCFF, 0.65f));
        MapState.Shape shape = new MapState.Shape("boundary", "polygon",
                List.of(new MapState.Point(-10, -20), new MapState.Point(30, 40)),
                0x55AA33, 0.4f, 3.5f, "all");
        MapState.EntityRule rule = new MapState.EntityRule("team:red", false, "enemy", "all");
        MapStatePacket packet = new MapStatePacket(
                icons, List.of(shape), List.of(rule), "fixed", 37, 12, -9,
                -320, 320, -160, 160, "arena_blue", true, MapVisibilityPolicy.FORCE_VISIBLE,
                false, MapState.PlayerMarkerMode.TEAM, "{\"text\":\"Ascent\",\"color\":\"gold\"}");

        MapStatePacket decoded = roundTrip(packet);

        assertEquals(icons, decoded.icons);
        assertEquals(List.of(shape), decoded.shapes);
        assertEquals(List.of(rule), decoded.entityRules);
        assertEquals("fixed", decoded.rotationMode);
        assertEquals(37, decoded.fixedRotation);
        assertEquals(12, decoded.offsetX);
        assertEquals(-9, decoded.offsetZ);
        assertEquals("arena_blue", decoded.overviewMapId);
        assertEquals(MapVisibilityPolicy.FORCE_VISIBLE, decoded.visibilityPolicy);
        assertEquals(false, decoded.minimapVisible);
        assertEquals(MapState.PlayerMarkerMode.TEAM, decoded.playerMarkerMode);
        assertEquals("{\"text\":\"Ascent\",\"color\":\"gold\"}", decoded.titleJson);
    }

    @Test
    void rejectsEntryCountsAboveTheProtocolLimit() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(MapStatePacket.FORMAT_VERSION);
            buffer.writeVarInt(MapStatePacket.MAX_ENTRIES + 1);
            assertThrows(IllegalArgumentException.class, () -> MapStatePacket.decode(buffer));
        } finally {
            ReferenceCountUtil.release(buffer);
        }
    }

    @Test
    void largeRecipientSnapshotFiltersMarkersBeforeEncoding() {
        MapState state = new MapState();
        for (int i = 0; i < 2000; i++) {
            String team = i % 2 == 0 ? "blue" : "red";
            state.putIcon(new MapState.Icon("marker-" + i, i * 1.25, -i * 0.75,
                    "enemy", 1, 0, "team:" + team));
        }

        MapStatePacket packet = MapStatePacket.from(state, UUID.randomUUID(), "Blue", "blue");
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MapStatePacket.encode(packet, buffer);

            assertEquals(1000, packet.icons.size());
            assertEquals(true, buffer.readableBytes() < 100_000);
            MapStatePacket decoded = MapStatePacket.decode(buffer);
            assertEquals(1000, decoded.icons.size());
            assertEquals(true, decoded.icons.stream().allMatch(icon ->
                    Integer.parseInt(icon.id().substring("marker-".length())) % 2 == 0));
            assertEquals(false, decoded.icons.stream().anyMatch(icon -> icon.x() == 1.25));
        } finally {
            ReferenceCountUtil.release(buffer);
        }
    }

    private static MapStatePacket roundTrip(MapStatePacket packet) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MapStatePacket.encode(packet, buffer);
            return MapStatePacket.decode(buffer);
        } finally {
            ReferenceCountUtil.release(buffer);
        }
    }
}
