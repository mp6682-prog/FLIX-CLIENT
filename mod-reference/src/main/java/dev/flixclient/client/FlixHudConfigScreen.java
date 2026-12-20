package dev.flixclient.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class FlixHudConfigScreen extends Screen {
    public FlixHudConfigScreen() {
        super(Text.literal("Flix HUD"));
    }

    @Override
    protected void init() {
        int centerX = width / 2;
        int startY = height / 2 - 78;
        int columnWidth = 148;
        int gap = 10;

        addToggle(centerX - columnWidth - gap / 2, startY, columnWidth, "FPS",
                FlixClient::isFpsEnabled, FlixClient::setFpsEnabled);
        addToggle(centerX + gap / 2, startY, columnWidth, "CPS",
                FlixClient::isCpsEnabled, FlixClient::setCpsEnabled);
        addToggle(centerX - columnWidth - gap / 2, startY + 36, columnWidth, "TPS",
                FlixClient::isTpsEnabled, FlixClient::setTpsEnabled);
        addToggle(centerX + gap / 2, startY + 36, columnWidth, "Saturation",
                FlixClient::isSaturationEnabled, FlixClient::setSaturationEnabled);
        addToggle(centerX - columnWidth - gap / 2, startY + 72, columnWidth, "TNT timer",
                FlixClient::isTntEnabled, FlixClient::setTntEnabled);
        addToggle(centerX + gap / 2, startY + 72, columnWidth, "Keystrokes",
                FlixClient::isKeystrokesEnabled, FlixClient::setKeystrokesEnabled);

        addDrawableChild(ButtonWidget.builder(Text.literal("Motion blur: unavailable"),
                button -> {}).dimensions(centerX - columnWidth, startY + 108, columnWidth * 2, 28).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> close())
                .dimensions(centerX - 70, startY + 148, 140, 28).build());
    }

    private void addToggle(int x, int y, int width, String name,
                           java.util.function.BooleanSupplier getter,
                           java.util.function.Consumer<Boolean> setter) {
        ButtonWidget button = ButtonWidget.builder(toggleLabel(name, getter.getAsBoolean()), current -> {
            boolean enabled = !getter.getAsBoolean();
            setter.accept(enabled);
            current.setMessage(toggleLabel(name, enabled));
        }).dimensions(x, y, width, 28).build();
        addDrawableChild(button);
    }

    private static Text toggleLabel(String name, boolean enabled) {
        return Text.literal(name + ": " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 104, 0xFFF2F4FF);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Press Right Shift to reopen · F8 toggles the entire HUD"),
                width / 2, height / 2 + 83, 0xFFB8BBD0);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Motion blur is not available in this preview."),
                width / 2, height / 2 + 101, 0xFF969AB0);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
