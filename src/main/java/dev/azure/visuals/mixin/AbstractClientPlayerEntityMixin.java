package dev.azure.visuals.mixin;

import dev.azure.visuals.AzureVisuals;
import dev.azure.visuals.Capes;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true, require = 0)
    private void azurevisuals$cape(CallbackInfoReturnable<SkinTextures> cir) {
        if (AzureVisuals.config == null || !AzureVisuals.config.showCapes) return;
        AbstractClientPlayerEntity self = (AbstractClientPlayerEntity) (Object) this;
        Identifier texture = Capes.textureFor(self.getName().getString());
        if (texture == null) return;
        SkinTextures skin = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(skin.body(), new AssetInfo.TextureAssetInfo(texture, texture),
                skin.elytra(), skin.model(), skin.secure()));
    }
}
