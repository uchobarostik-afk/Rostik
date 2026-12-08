package dev.azure.visuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.Map;

public class HudEditorScreen extends Screen {
    private String dragging;
    private int offsetX, offsetY;

    public HudEditorScreen() {
        super(Text.literal("HUD editor"));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        for (int[] b : Hud.BOUNDS.values()) {
            int x2 = b[0] + b[2];
            int y2 = b[1] + b[3];
            ctx.fill(b[0] - 1, b[1] - 1, x2 + 1, b[1], Theme.accent());
            ctx.fill(b[0] - 1, y2, x2 + 1, y2 + 1, Theme.accent());
            ctx.fill(b[0] - 1, b[1], b[0], y2, Theme.accent());
            ctx.fill(x2, b[1], x2 + 1, y2, Theme.accent());
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "Перетягуй елементи мишкою. ПКМ: скинути все. Esc: зберегти",
                width / 2, height / 2 - 50, Theme.TEXT);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 1) {
            AzureVisuals.config.positions.clear();
            return true;
        }
        for (Map.Entry<String, int[]> e : Hud.BOUNDS.entrySet()) {
            int[] b = e.getValue();
            if (click.x() >= b[0] && click.x() < b[0] + b[2] && click.y() >= b[1] && click.y() < b[1] + b[3]) {
                dragging = e.getKey();
                offsetX = (int) click.x() - b[0];
                offsetY = (int) click.y() - b[1];
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(click, dx, dy);
        AzureVisuals.config.positions.put(dragging,
                new int[]{(int) click.x() - offsetX, (int) click.y() - offsetY});
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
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
