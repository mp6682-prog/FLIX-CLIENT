package dev.flixclient.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ClientModInitializer;

public final class FlixClient implements ClientModInitializer {
    private static boolean hudVisible = true;
    private static boolean toggleKeyDown;

    @Override
    public void onInitializeClient() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> renderHud(context));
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

        if (!hudVisible || client.options.hudHidden) {
            return;
        }

        String label = "FLIX  " + client.getCurrentFps() + " FPS";
        int width = client.textRenderer.getWidth(label);
        int x = context.getScaledWindowWidth() - width - 24;
        int y = 12;

        context.fill(x - 9, y - 6, x + width + 9, y + 15, 0xCC111421);
        context.fill(x - 9, y - 6, x - 6, y + 15, 0xFFB88AFF);
        context.drawText(client.textRenderer, label, x, y, 0xFFF2F4FF, true);
    }
}
