package dev.flixclient.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ClientModInitializer;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FlixClient implements ClientModInitializer {
    private static final Identifier CUSTOM_SKIN = Identifier.of("flixclient", "custom_skin");
    private static boolean hudVisible = true;
    private static boolean toggleKeyDown;
    private static boolean customSkinLoaded;

    @Override
    public void onInitializeClient() {
        loadLocalSkin();
        HudRenderCallback.EVENT.register((context, tickCounter) -> renderHud(context));
    }

    public static boolean hasCustomSkin() {
        return customSkinLoaded;
    }

    public static Identifier customSkinTexture() {
        return CUSTOM_SKIN;
    }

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
