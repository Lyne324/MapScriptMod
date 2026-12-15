package io.github.lyne324.mapscript.network;

public enum MapVisibilityPolicy {
    CLIENT,
    FORCE_VISIBLE,
    FORCE_HIDDEN;

    public static MapVisibilityPolicy fromId(String id) {
        return switch (id) {
            case "client" -> CLIENT;
            case "force_visible" -> FORCE_VISIBLE;
            case "force_hidden" -> FORCE_HIDDEN;
            default -> throw new IllegalArgumentException(
                    "Visibility policy must be 'client', 'force_visible', or 'force_hidden'");
        };
    }

    public String id() {
        return switch (this) {
            case CLIENT -> "client";
            case FORCE_VISIBLE -> "force_visible";
            case FORCE_HIDDEN -> "force_hidden";
        };
    }

    public boolean isVisible(boolean clientVisible) {
        return switch (this) {
            case CLIENT -> clientVisible;
            case FORCE_VISIBLE -> true;
            case FORCE_HIDDEN -> false;
        };
    }
}
