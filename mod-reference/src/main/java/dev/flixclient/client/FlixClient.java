package dev.flixclient.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.text.Text;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

public final class FlixClient implements ClientModInitializer {
    private static final Identifier CUSTOM_SKIN = Identifier.of("flixclient", "custom_skin");
    private static final Deque<Long> CLICK_TIMES = new ArrayDeque<>();
    private static final Deque<Long> TICK_TIMES = new ArrayDeque<>();
    private static boolean hudVisible = true;
    private static boolean toggleKeyDown;
    private static boolean customSkinLoaded;
    private static boolean fpsEnabled = true;
    private static boolean cpsEnabled = true;
    private static boolean tpsEnabled = true;
    private static boolean saturationEnabled = true;
    private static boolean tntEnabled = true;
    private static boolean keystrokesEnabled = true;
    private static boolean leftMouseDown;
    private static double estimatedTps = 20.0;
    private static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        loadLocalSkin();
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flixclient.open_hud_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.flixclient"));
        ClientTickEvents.END_CLIENT_TICK.register(FlixClient::onClientTick);
        HudRenderCallback.EVENT.register((context, tickCounter) -> renderHud(context));
    }

    private static void onClientTick(MinecraftClient client) {
        while (menuKey.wasPressed()) {
            client.setScreen(new FlixHudConfigScreen());
        }
        if (client.world == null || client.player == null) {
            TICK_TIMES.clear();
            estimatedTps = 20.0;
            return;
        }

        long now = System.nanoTime();
        TICK_TIMES.addLast(now);
        while (!TICK_TIMES.isEmpty() && now - TICK_TIMES.peekFirst() > 10_000_000_000L) {
            TICK_TIMES.removeFirst();
        }
        if (TICK_TIMES.size() >= 2) {
            long elapsed = now - TICK_TIMES.peekFirst();
            estimatedTps = Math.min(20.0, (TICK_TIMES.size() - 1) * 1_000_000_000.0 / elapsed);
        }
    }

    public static boolean hasCustomSkin() {
        return customSkinLoaded;
    }

    public static Identifier customSkinTexture() {
        return CUSTOM_SKIN;
    }

    public static boolean isFpsEnabled() { return fpsEnabled; }
    public static void setFpsEnabled(boolean enabled) { fpsEnabled = enabled; }
    public static boolean isCpsEnabled() { return cpsEnabled; }
    public static void setCpsEnabled(boolean enabled) { cpsEnabled = enabled; }
    public static boolean isTpsEnabled() { return tpsEnabled; }
    public static void setTpsEnabled(boolean enabled) { tpsEnabled = enabled; }
    public static boolean isSaturationEnabled() { return saturationEnabled; }
    public static void setSaturationEnabled(boolean enabled) { saturationEnabled = enabled; }
    public static boolean isTntEnabled() { return tntEnabled; }
    public static void setTntEnabled(boolean enabled) { tntEnabled = enabled; }
    public static boolean isKeystrokesEnabled() { return keystrokesEnabled; }
    public static void setKeystrokesEnabled(boolean enabled) { keystrokesEnabled = enabled; }

    private static void loadLocalSkin() {
        Path skinFile = Path.of(System.getProperty("user.home"), ".flixclient", "custom-skin.png");
        if (!Files.isRegularFile(skinFile)) {
            return;
        }

        try (InputStream input = Files.newInputStream(skinFile)) {
            NativeImage image = NativeImage.read(input);
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                image.close();
                throw new IllegalArgumentException("Expected a 64x64 Minecraft skin PNG.");
            }
            MinecraftClient.getInstance().getTextureManager().registerTexture(
                    CUSTOM_SKIN, new NativeImageBackedTexture(image));
            customSkinLoaded = true;
        } catch (Exception ex) {
            System.err.println("[Flix] Could not load local skin: " + ex.getMessage());
        }
    }

    private static void renderHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getWindow() == null) {
            return;
        }

        boolean keyDown = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_F8) == GLFW.GLFW_PRESS;
        if (keyDown && !toggleKeyDown) {
            hudVisible = !hudVisible;
        }
        toggleKeyDown = keyDown;

        if (!hudVisible || client.options.hudHidden || client.player == null || client.world == null) {
            return;
        }

        long now = System.nanoTime();
        boolean mouseDown = GLFW.glfwGetMouseButton(client.getWindow().getHandle(),
                GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (mouseDown && !leftMouseDown) {
            CLICK_TIMES.addLast(now);
        }
        leftMouseDown = mouseDown;
        while (!CLICK_TIMES.isEmpty() && now - CLICK_TIMES.peekFirst() > 1_000_000_000L) {
            CLICK_TIMES.removeFirst();
        }

        Deque<String> lines = new ArrayDeque<>();
        if (fpsEnabled) lines.add("FPS  " + client.getCurrentFps());
        if (cpsEnabled) lines.add("CPS  " + CLICK_TIMES.size());
        if (tpsEnabled) lines.add(String.format(Locale.ROOT, "TPS  %.1f", estimatedTps));
        if (saturationEnabled) {
            lines.add(String.format(Locale.ROOT, "SAT  %.1f", client.player.getHungerManager().getSaturationLevel()));
        }
        if (tntEnabled) {
            client.world.getEntitiesByClass(TntEntity.class, client.player.getBoundingBox().expand(16),
                    entity -> true).stream().min(java.util.Comparator.comparingDouble(
                    entity -> entity.squaredDistanceTo(client.player))).ifPresent(tnt ->
                    lines.add("TNT  " + String.format(Locale.ROOT, "%.1fs", Math.max(0, tnt.getFuse()) / 20.0)));
        }

        int x = context.getScaledWindowWidth() - 116;
        int y = 12;
        int row = 19;
        int panelHeight = lines.size() * row + 12;
        if (!lines.isEmpty()) {
            context.fill(x - 9, y - 6, x + 106, y + panelHeight - 4, 0xCC111421);
            context.fill(x - 9, y - 6, x - 6, y + panelHeight - 4, 0xFFB88AFF);
            for (String line : lines) {
                context.drawText(client.textRenderer, line, x, y, 0xFFF2F4FF, true);
                y += row;
            }
        }

        if (keystrokesEnabled) {
            int bottom = context.getScaledWindowHeight() - 48;
            drawKey(context, client, "W", client.options.forwardKey.isPressed(), 34, bottom);
            drawKey(context, client, "A", client.options.leftKey.isPressed(), 12, bottom + 22);
            drawKey(context, client, "S", client.options.backKey.isPressed(), 34, bottom + 22);
            drawKey(context, client, "D", client.options.rightKey.isPressed(), 56, bottom + 22);
            drawKey(context, client, "JUMP", client.options.jumpKey.isPressed(), 12, bottom + 44, 66);
            drawKey(context, client, "LMB", mouseDown, 84, bottom, 48);
            drawKey(context, client, "RMB", GLFW.glfwGetMouseButton(client.getWindow().getHandle(),
                    GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS, 84, bottom + 22, 48);
        }
    }

    private static void drawKey(DrawContext context, MinecraftClient client, String label,
                                boolean pressed, int x, int y) {
        drawKey(context, client, label, pressed, x, y, 20);
    }

    private static void drawKey(DrawContext context, MinecraftClient client, String label,
                                boolean pressed, int x, int y, int width) {
        int background = pressed ? 0xFF7956D8 : 0xCC111421;
        context.fill(x, y, x + width, y + 19, background);
        context.drawCenteredTextWithShadow(client.textRenderer, Text.literal(label),
                x + width / 2, y + 5, 0xFFF2F4FF);
    }
}
