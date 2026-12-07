package dev.azure.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

public class MenuScreen extends Screen {
    private int index;

    public MenuScreen() {
        super(Text.literal("Azure Visuals"));
    }

    @Override
    protected void init() {
        index = 0;
        Config c = AzureVisuals.config;
        toggle("Watermark", () -> c.watermark, () -> c.watermark = !c.watermark);
        toggle("FPS / XYZ", () -> c.info, () -> c.info = !c.info);
        toggle("Броня", () -> c.armor, () -> c.armor = !c.armor);
        toggle("Ефекти зілль", () -> c.effects, () -> c.effects = !c.effects);
        toggle("Target HUD", () -> c.targetHud, () -> c.targetHud = !c.targetHud);
        toggle("Частинки удару", () -> c.hitParticles, () -> c.hitParticles = !c.hitParticles);
        toggle("Слід", () -> c.trail, () -> c.trail = !c.trail);
        toggle("Коло стрибка", () -> c.jumpCircle, () -> c.jumpCircle = !c.jumpCircle);
        toggle("China hat", () -> c.chinaHat, () -> c.chinaHat = !c.chinaHat);
        toggle("Приціл", () -> c.crosshair, () -> c.crosshair = !c.crosshair);
    }

    private void toggle(String name, BooleanSupplier get, Runnable flip) {
        int x = width / 2 - 155 + (index % 2) * 160;
        int y = height / 2 - 55 + (index / 2) * 24;
        index++;
        addDrawableChild(ButtonWidget.builder(label(name, get), button -> {
            flip.run();
            button.setMessage(label(name, get));
        }).dimensions(x, y, 150, 20).build());
    }

    private static Text label(String name, BooleanSupplier get) {
        return Text.literal(name + (get.getAsBoolean() ? ": §bON" : ": §7OFF"));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(width / 2 - 165, height / 2 - 80, width / 2 + 165, height / 2 + 70, Hud.BG);
        ctx.fill(width / 2 - 165, height / 2 - 80, width / 2 + 165, height / 2 - 78, Hud.ACCENT);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 70, Hud.ACCENT);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        AzureVisuals.config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
