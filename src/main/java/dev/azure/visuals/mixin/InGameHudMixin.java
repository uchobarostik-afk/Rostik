package dev.azure.visuals.mixin;

import dev.azure.visuals.Tweaks;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    // the second sprite drawn by renderHotbar is the selection frame, argument 2 is its x
    @ModifyArg(method = "renderHotbar", require = 0, index = 2, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private int azurevisuals$smoothSelection(int x) {
        return x + Tweaks.hotbarOffset();
    }
}
