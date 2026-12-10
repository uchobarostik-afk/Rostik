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
        if (AzureVisuals.config == null || !AzureVisuals.config.nickMarks) return;
        // only on the client thread, so the integrated server's chat stays untouched
        if (!MinecraftClient.getInstance().isOnThread()) return;
        if (!((Object) this instanceof PlayerEntity player)) return;
        int kind = AzureVisuals.config.nickKind(player.getName().getString());
        if (kind == 0 || (kind == 1 && !AzureVisuals.config.friendGreen)) return;
        Formatting color = kind == 1 ? Formatting.GREEN : kind == 2 ? Formatting.RED : Formatting.GOLD;
        String icon = kind == 1 ? "★ " : kind == 2 ? "✖ " : "♛ ";
        cir.setReturnValue(Text.empty().append(Text.literal(icon)).append(cir.getReturnValue()).formatted(color));
    }
}
