package dev.azure.visuals.mixin;

import dev.azure.visuals.Extras;
import dev.azure.visuals.More;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void azurevisuals$zoom(Camera camera, float tickProgress, boolean changingFov,
                                   CallbackInfoReturnable<Float> cir) {
        if (changingFov) cir.setReturnValue(cir.getReturnValueF() * Extras.zoomFactor() * More.sprintFactor(net.minecraft.client.MinecraftClient.getInstance()));
    }
}
