package io.github.lyne324.mapscript.client;

import io.github.lyne324.mapscript.MapScript;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.function.Supplier;

public final class MinimapSettingsScreen extends Screen {
    private static final int BUTTON_WIDTH = 280;
    private static final int ROW_HEIGHT = 24;
    private static final int SETTING_COUNT = 13;
    private final Screen parent;
    private Component saveStatus;
    private int doneButtonY;

    public MinimapSettingsScreen(Screen parent) {
        super(Component.translatable("gui.mapscript.client_settings.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int contentHeight = ROW_HEIGHT * SETTING_COUNT + 34;
        int firstY = (height - contentHeight) / 2;
        int x = (width - BUTTON_WIDTH) / 2;
        int y = firstY;

        addSettingButton(x, y, anchorLabel(), button -> {
            ClientSettings.Anchor[] anchors = ClientSettings.Anchor.values();
            int next = (ClientSettings.ANCHOR.get().ordinal() + 1) % anchors.length;
            ClientSettings.ANCHOR.set(anchors[next]);
            saveSettings();
            button.setMessage(anchorLabel());
        });
        y += ROW_HEIGHT;

        addSettingSlider(x, y, ClientSettings.COMPACT_SIZE, 80, 320, MinimapSettingsScreen::compactSizeLabel);
        y += ROW_HEIGHT;

        addSettingSlider(x, y, ClientSettings.EXPANDED_SIZE_PERCENT, 50, 100, MinimapSettingsScreen::expandedSizeLabel);
        y += ROW_HEIGHT;

        addSettingSlider(x, y, ClientSettings.HANDHELD_SIZE_PERCENT, 25, 80, MinimapSettingsScreen::handheldSizeLabel);
        y += ROW_HEIGHT;

        addSettingSlider(x, y, ClientSettings.BACKGROUND_OPACITY_PERCENT, 0, 100, MinimapSettingsScreen::backgroundOpacityLabel);
        y += ROW_HEIGHT;

        addSettingButton(x, y, borderVisibilityLabel(), button -> {
            ClientSettings.SHOW_BORDER.set(!ClientSettings.SHOW_BORDER.get());
            saveSettings();
            button.setMessage(borderVisibilityLabel());
        });
        y += ROW_HEIGHT;

        addSettingSlider(x, y, ClientSettings.BORDER_OPACITY_PERCENT, 0, 100, MinimapSettingsScreen::borderOpacityLabel);
        y += ROW_HEIGHT;
        addSettingButton(x, y, ceilingTransparencyLabel(), button -> {
            ClientSettings.CEILING_TRANSPARENCY.set(!ClientSettings.CEILING_TRANSPARENCY.get());
            saveSettings();
            button.setMessage(ceilingTransparencyLabel());
        });
        y += ROW_HEIGHT;
        addSettingButton(x, y, overviewMapRenderingLabel(), button -> {
            ClientSettings.OVERVIEW_MAP_RENDERING.set(!ClientSettings.OVERVIEW_MAP_RENDERING.get());
            saveSettings();
            button.setMessage(overviewMapRenderingLabel());
        });
        y += ROW_HEIGHT;
        addSettingButton(x, y, terrainRenderingLabel(), button -> {
            ClientSettings.TERRAIN_RENDERING.set(!ClientSettings.TERRAIN_RENDERING.get());
            saveSettings();
            button.setMessage(terrainRenderingLabel());
        });
        y += ROW_HEIGHT;
        addSettingButton(x, y, playerFaceIconsLabel(), button -> {
            ClientSettings.PLAYER_FACE_ICONS.set(!ClientSettings.PLAYER_FACE_ICONS.get());
            saveSettings();
            button.setMessage(playerFaceIconsLabel());
        });
        y += ROW_HEIGHT;
        addSettingSlider(x, y, ClientSettings.PLAYER_ICON_SIZE_PERCENT, 25, 200, MinimapSettingsScreen::playerIconSizeLabel);
        y += ROW_HEIGHT;
        addSettingSlider(x, y, ClientSettings.SELF_PLAYER_ICON_SIZE_PERCENT, 25, 200, MinimapSettingsScreen::selfPlayerIconSizeLabel);
        doneButtonY = y + ROW_HEIGHT + 4;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(x, doneButtonY, BUTTON_WIDTH, 20)
                .build());
    }

    private void addSettingSlider(int x, int y, ForgeConfigSpec.IntValue setting, int min, int max,
                                  Supplier<Component> label) {
        addRenderableWidget(new SettingSlider(x, y, setting, min, max, label));
    }

    private final class SettingSlider extends AbstractSliderButton {
        private final ForgeConfigSpec.IntValue setting;
        private final int min;
        private final int max;
        private final Supplier<Component> label;

        private SettingSlider(int x, int y, ForgeConfigSpec.IntValue setting, int min, int max,
                              Supplier<Component> label) {
            super(x, y, BUTTON_WIDTH, 20, label.get(),
                    (setting.get() - min) / (double) (max - min));
            this.setting = setting;
            this.min = min;
            this.max = max;
            this.label = label;
        }

        @Override
        protected void updateMessage() {
            setMessage(label.get());
        }

        @Override
        protected void applyValue() {
            setting.set(min + (int) Math.round(value * (max - min)));
            saveSettings();
        }
    }

    private void addSettingButton(int x, int y, Component label, Button.OnPress action) {
        addRenderableWidget(Button.builder(label, action)
                .bounds(x, y, BUTTON_WIDTH, 20)
                .build());
    }

    private void saveSettings() {
        try {
            ClientSettings.SPEC.save();
            saveStatus = Component.translatable("gui.mapscript.client_settings.saved");
        } catch (RuntimeException exception) {
            MapScript.LOGGER.error("Failed to save MapScript client settings", exception);
            saveStatus = Component.translatable("gui.mapscript.client_settings.save_failed");
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2,
                doneButtonY - ROW_HEIGHT * SETTING_COUNT - 14, 0xFFFFFFFF);
        if (saveStatus != null) {
            graphics.drawCenteredString(font, saveStatus, width / 2, height - 16, 0xFFFFFFFF);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component anchorLabel() {
        return Component.translatable("gui.mapscript.client_settings.anchor",
                Component.translatable("gui.mapscript.client_settings.anchor."
                        + ClientSettings.ANCHOR.get().name().toLowerCase(java.util.Locale.ROOT)));
    }

    private static Component compactSizeLabel() {
        return Component.translatable("gui.mapscript.client_settings.compact_size", ClientSettings.COMPACT_SIZE.get());
    }

    private static Component expandedSizeLabel() {
        return Component.translatable("gui.mapscript.client_settings.expanded_size",
                ClientSettings.EXPANDED_SIZE_PERCENT.get());
    }

    private static Component handheldSizeLabel() {
        return Component.translatable("gui.mapscript.client_settings.handheld_size",
                ClientSettings.HANDHELD_SIZE_PERCENT.get());
    }

    private static Component backgroundOpacityLabel() {
        return Component.translatable("gui.mapscript.client_settings.background_opacity",
                ClientSettings.BACKGROUND_OPACITY_PERCENT.get());
    }

    private static Component borderVisibilityLabel() {
        return Component.translatable("gui.mapscript.client_settings.border",
                Component.translatable(ClientSettings.SHOW_BORDER.get()
                        ? "gui.mapscript.client_settings.enabled"
                        : "gui.mapscript.client_settings.disabled"));
    }

    private static Component borderOpacityLabel() {
        return Component.translatable("gui.mapscript.client_settings.border_opacity",
                ClientSettings.BORDER_OPACITY_PERCENT.get());
    }

    private static Component ceilingTransparencyLabel() {
        return Component.translatable("gui.mapscript.client_settings.ceiling_transparency",
                Component.translatable(ClientSettings.CEILING_TRANSPARENCY.get()
                        ? "gui.mapscript.client_settings.enabled"
                        : "gui.mapscript.client_settings.disabled"));
    }

    private static Component terrainRenderingLabel() {
        return Component.translatable("gui.mapscript.client_settings.terrain_rendering",
                Component.translatable(ClientSettings.TERRAIN_RENDERING.get()
                        ? "gui.mapscript.client_settings.enabled"
                        : "gui.mapscript.client_settings.disabled"));
    }

    private static Component playerFaceIconsLabel() {
        return Component.translatable("gui.mapscript.client_settings.player_face_icons",
                Component.translatable(ClientSettings.PLAYER_FACE_ICONS.get()
                        ? "gui.mapscript.client_settings.enabled"
                        : "gui.mapscript.client_settings.disabled"));
    }

    private static Component playerIconSizeLabel() {
        return Component.translatable("gui.mapscript.client_settings.player_icon_size",
                ClientSettings.PLAYER_ICON_SIZE_PERCENT.get());
    }

    private static Component selfPlayerIconSizeLabel() {
        return Component.translatable("gui.mapscript.client_settings.self_player_icon_size",
                ClientSettings.SELF_PLAYER_ICON_SIZE_PERCENT.get());
    }

    private static Component overviewMapRenderingLabel() {
        return Component.translatable("gui.mapscript.client_settings.overview_map_rendering",
                Component.translatable(ClientSettings.OVERVIEW_MAP_RENDERING.get()
                        ? "gui.mapscript.client_settings.enabled"
                        : "gui.mapscript.client_settings.disabled"));
    }
}
