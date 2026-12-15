package io.github.lyne324.mapscript.client;

import io.github.lyne324.mapscript.network.MapVisibilityPolicy;

import java.util.Objects;

public final class MinimapDisplayState {
    private boolean clientVisible = true;
    private boolean expanded;
    private boolean handheldMode;
    private boolean serverVisibilityAllowed = true;
    private MapVisibilityPolicy visibilityPolicy = MapVisibilityPolicy.CLIENT;

    public boolean isVisible() {
        return serverVisibilityAllowed && visibilityPolicy.isVisible(clientVisible);
    }

    public boolean isExpanded() {
        return expanded && isVisible() && !handheldMode;
    }

    public boolean isHandheldMode() {
        return handheldMode;
    }

    public void toggleClientVisibility() {
        if (visibilityPolicy != MapVisibilityPolicy.CLIENT || !serverVisibilityAllowed) {
            return;
        }
        clientVisible = !clientVisible;
        if (!clientVisible) {
            expanded = false;
        }
    }

    public void toggleExpanded() {
        if (!isVisible() || handheldMode) {
            return;
        }
        expanded = !expanded;
    }

    public void setHandheldMode(boolean enabled) {
        handheldMode = enabled;
        if (enabled) {
            expanded = false;
        }
    }

    public void setVisibilityPolicy(MapVisibilityPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        if (visibilityPolicy == policy) {
            return;
        }

        visibilityPolicy = policy;
        if (!isVisible()) {
            expanded = false;
        }
    }

    public void setServerVisibilityAllowed(boolean allowed) {
        serverVisibilityAllowed = allowed;
        if (!allowed) {
            expanded = false;
        }
    }

    public boolean shouldCaptureMouse() {
        return isVisible() && (isExpanded() || handheldMode);
    }
}
