package dev.azure.visuals.mixin;

import dev.azure.visuals.Tweaks;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public class HandledScreenMixin {
    /** Puts the close off so the closing animation can play; Tweaks closes the window when it ends. */
    @Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 0)
    private void azurevisuals$closeAnimation(CallbackInfo ci) {
        if (Tweaks.delayClose((Screen) (Object) this)) ci.cancel();
    }
}
