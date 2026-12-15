package io.github.lyne324.mapscript.client;

import io.github.lyne324.mapscript.network.MapVisibilityPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinimapDisplayStateTest {
    @Test
    void hidingTheMapCollapsesExpandedModeAndRestoresMouseCapture() {
        MinimapDisplayState state = new MinimapDisplayState();
        state.toggleExpanded();
        assertTrue(state.isExpanded());
        assertTrue(state.shouldCaptureMouse());

        state.toggleClientVisibility();
        assertFalse(state.isVisible());
        assertFalse(state.isExpanded());
        assertFalse(state.shouldCaptureMouse());

        state.toggleClientVisibility();
        assertTrue(state.isVisible());
        assertFalse(state.isExpanded());
    }

    @Test
    void serverVisibilityPoliciesTakePrecedenceOverTheClientToggle() {
        MinimapDisplayState state = new MinimapDisplayState();
        state.toggleClientVisibility();
        assertFalse(state.isVisible());

        state.setVisibilityPolicy(MapVisibilityPolicy.FORCE_VISIBLE);
        assertTrue(state.isVisible());
        state.toggleClientVisibility();
        assertTrue(state.isVisible());
        state.setVisibilityPolicy(MapVisibilityPolicy.CLIENT);
        assertFalse(state.isVisible());

        state.setVisibilityPolicy(MapVisibilityPolicy.FORCE_HIDDEN);
        state.toggleClientVisibility();
        assertFalse(state.isVisible());
        assertFalse(state.shouldCaptureMouse());
    }

    @Test
    void handheldAndExpandedModesAreMutuallyExclusive() {
        MinimapDisplayState state = new MinimapDisplayState();
        state.toggleExpanded();
        state.setHandheldMode(true);

        assertFalse(state.isExpanded());
        assertTrue(state.isHandheldMode());
        assertTrue(state.shouldCaptureMouse());

        state.setHandheldMode(false);
        assertFalse(state.shouldCaptureMouse());
    }
}
