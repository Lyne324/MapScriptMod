package io.github.lyne324.mapscript.client;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientSettings {
    public enum Anchor {
        TOP_RIGHT,
        TOP_LEFT,
        BOTTOM_RIGHT,
        BOTTOM_LEFT,
        CENTER
    }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<Anchor> ANCHOR;
    public static final ForgeConfigSpec.IntValue COMPACT_SIZE;
    public static final ForgeConfigSpec.IntValue EXPANDED_SIZE_PERCENT;
    public static final ForgeConfigSpec.IntValue HANDHELD_SIZE_PERCENT;
    public static final ForgeConfigSpec.IntValue BACKGROUND_OPACITY_PERCENT;
    public static final ForgeConfigSpec.BooleanValue SHOW_BORDER;
    public static final ForgeConfigSpec.IntValue BORDER_OPACITY_PERCENT;
    public static final ForgeConfigSpec.BooleanValue CEILING_TRANSPARENCY;
    public static final ForgeConfigSpec.BooleanValue OVERVIEW_MAP_RENDERING;
    public static final ForgeConfigSpec.BooleanValue TERRAIN_RENDERING;
    public static final ForgeConfigSpec.BooleanValue PLAYER_FACE_ICONS;
    public static final ForgeConfigSpec.IntValue PLAYER_ICON_SIZE_PERCENT;
    public static final ForgeConfigSpec.IntValue SELF_PLAYER_ICON_SIZE_PERCENT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("ui");
        ANCHOR = builder.defineEnum("anchor", Anchor.TOP_RIGHT);
        COMPACT_SIZE = builder.defineInRange("compactSize", 160, 80, 320);
        EXPANDED_SIZE_PERCENT = builder.defineInRange("expandedSizePercent", 100, 50, 100);
        HANDHELD_SIZE_PERCENT = builder.defineInRange("handheldSizePercent", 50, 25, 80);
        BACKGROUND_OPACITY_PERCENT = builder.defineInRange("backgroundOpacityPercent", 69, 0, 100);
        SHOW_BORDER = builder.define("showBorder", true);
        BORDER_OPACITY_PERCENT = builder.defineInRange("borderOpacityPercent", 100, 0, 100);
        CEILING_TRANSPARENCY = builder.define("ceilingTransparency", true);
        OVERVIEW_MAP_RENDERING = builder.define("overviewMapRendering", true);
        TERRAIN_RENDERING = builder.define("terrainRendering", false);
        PLAYER_FACE_ICONS = builder.define("playerFaceIcons", true);
        PLAYER_ICON_SIZE_PERCENT = builder.defineInRange("playerIconSizePercent", 50, 25, 200);
        SELF_PLAYER_ICON_SIZE_PERCENT = builder.defineInRange("selfPlayerIconSizePercent", 50, 25, 200);
        builder.pop();
        SPEC = builder.build();
    }

    private ClientSettings() {}
}
