package dev.azure.visuals.mixin;

import dev.azure.visuals.Tweaks;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Own colors for the sky, clouds and stars. Only the client's picture changes, nothing is sent to the server.
 * The handlers take no arguments from the target on purpose and check the type of the value, so a game update
 * that changes these methods leaves the sky unchanged instead of breaking the game.
 */
@Mixin(ClientWorld.class)
public class ClientWorldMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void azurevisuals$sky(CallbackInfoReturnable<Integer> cir) {
        int rgb = Tweaks.skyRgb();
        Object value = cir.getReturnValue();
        if (rgb != -1 && value instanceof Integer) cir.setReturnValue(0xFF000000 | rgb);
    }

    @Inject(method = "getCloudsColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void azurevisuals$clouds(CallbackInfoReturnable<Integer> cir) {
        int rgb = Tweaks.cloudRgb();
        Object value = cir.getReturnValue();
        if (rgb != -1 && value instanceof Integer) cir.setReturnValue(0xFF000000 | rgb);
    }

    @Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true, require = 0)
    private void azurevisuals$stars(CallbackInfoReturnable<Float> cir) {
        Object value = cir.getReturnValue();
        if (!(value instanceof Float original)) return;
        float brightness = Tweaks.starBrightness(original);
        if (brightness >= 0f) cir.setReturnValue(brightness);
    }
}
