package dev.azure.visuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.Arrays;

/** 8x8 pixel editor for the custom hit particle. */
public class ParticleEditorScreen extends Screen {
    private static final int CELL = 18;
    private static final int[] PALETTE = {0xFFFF4D6D, 0xFFFB923C, 0xFFFFD84A, 0xFF4ADE80,
            0xFF38BDF8, 0xFFA78BFA, 0xFFFFFFFF, 0xFF111111};
    private int color = PALETTE[0];

    public ParticleEditorScreen() {
        super(Text.literal("Particle editor"));
    }

    private int left() {
        return width / 2 - CELL * 4;
    }

    private int top() {
        return height / 2 - CELL * 4 - 10;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int[] pixels = AzureVisuals.config.drawing;
        ctx.drawCenteredTextWithShadow(textRenderer, "ЛКМ: малювати   ПКМ: стерти", width / 2, top() - 14, Theme.TEXT);
        for (int i = 0; i < 64; i++) {
            int x = left() + (i % 8) * CELL;
            int y = top() + (i / 8) * CELL;
            ctx.fill(x, y, x + CELL - 1, y + CELL - 1, pixels[i] == 0 ? 0xFF273244 : pixels[i]);
        }
        int py = top() + CELL * 8 + 8;
        for (int i = 0; i < PALETTE.length; i++) {
            int x = left() + i * CELL;
            if (PALETTE[i] == color) ctx.fill(x - 1, py - 1, x + CELL, py + CELL, 0xFFFFFFFF);
            ctx.fill(x, py, x + CELL - 1, py + CELL - 1, PALETTE[i]);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "[ Очистити ]", width / 2 - 40, py + CELL + 8, Theme.TEXT);
        ctx.drawCenteredTextWithShadow(textRenderer, "[ Готово ]", width / 2 + 40, py + CELL + 8, Theme.accent());
        super.render(ctx, mouseX, mouseY, delta);
    }

    private boolean paint(Click click) {
        int col = (int) Math.floor((click.x() - left()) / CELL);
        int row = (int) Math.floor((click.y() - top()) / CELL);
        if (col < 0 || col > 7 || row < 0 || row > 7) return false;
        AzureVisuals.config.drawing[row * 8 + col] = click.button() == 1 ? 0 : color;
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (paint(click)) return true;
        int py = top() + CELL * 8 + 8;
        if (click.y() >= py && click.y() < py + CELL) {
            int i = (int) Math.floor((click.x() - left()) / CELL);
            if (i >= 0 && i < PALETTE.length) color = PALETTE[i];
            return true;
        }
        if (click.y() >= py + CELL + 4 && click.y() < py + CELL + 22) {
            if (click.x() < width / 2.0) Arrays.fill(AzureVisuals.config.drawing, 0);
            else close();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        return paint(click) || super.mouseDragged(click, dx, dy);
    }

    @Override
    public void close() {
        AzureVisuals.config.particleType = HitParticles.NAMES.length - 1;
        AzureVisuals.config.save();
        client.setScreen(new MenuScreen());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
