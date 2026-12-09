package dev.azure.visuals.mixin;

import dev.azure.visuals.AccountScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("RETURN"), require = 0)
    private void azurevisuals$accountButton(CallbackInfo ci) {
        // next to the lowest wide button; the title menu has Singleplayer, Multiplayer and Realms there
        ClickableWidget anchor = null;
        for (var child : this.children()) {
            if (child instanceof ClickableWidget widget && widget.getWidth() >= 200
                    && (anchor == null || widget.getY() > anchor.getY())) anchor = widget;
        }
        int x = anchor == null ? 6 : anchor.getX() + anchor.getWidth() + 4;
        int y = anchor == null ? 6 : anchor.getY();
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Акаунт"),
                b -> this.client.setScreen(new AccountScreen(this))).dimensions(x, y, 70, 20).build());
    }
}
