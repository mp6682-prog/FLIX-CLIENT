package dev.flixclient.mixin;

import dev.flixclient.client.FlixClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void flix$useLocalSkin(CallbackInfoReturnable<SkinTextures> callback) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!FlixClient.hasCustomSkin() || client.player != (Object) this) {
            return;
        }

        SkinTextures current = callback.getReturnValue();
        callback.setReturnValue(new SkinTextures(
                FlixClient.customSkinTexture(),
                current.textureUrl(),
                current.capeTexture(),
                current.elytraTexture(),
                current.model(),
                current.secure()
        ));
    }
}
