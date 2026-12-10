package dev.azure.visuals.mixin;

import dev.azure.visuals.AzureVisuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true, require = 0)
    private void azurevisuals$friendColor(CallbackInfoReturnable<Text> cir) {
        if (AzureVisuals.config == null || !AzureVisuals.config.friendGreen) return;
        // only on the client thread, so the integrated server's chat stays untouched
        if (!MinecraftClient.getInstance().isOnThread()) return;
        if ((Object) this instanceof PlayerEntity player && AzureVisuals.config.isFriend(player.getName().getString())) {
            cir.setReturnValue(Text.empty().append(cir.getReturnValue()).formatted(Formatting.GREEN));
        }
    }
}
