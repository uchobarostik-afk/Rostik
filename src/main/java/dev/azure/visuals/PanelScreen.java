package dev.azure.visuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Small dark window used by the extra screens (capes, planner, notes). */
abstract class PanelScreen extends Screen {
    static final int PW = 300, PH = 224;

    private record Zone(int x, int y, int w, int h, Runnable action) {
    }

    private final List<Zone> zones = new ArrayList<>();
    private final Screen parent;
    private final String heading;

    PanelScreen(String heading, Screen parent) {
        super(Text.literal(heading));
        this.heading = heading;
        this.parent = parent;
    }

    int px() {
        return (width - PW) / 2;
    }

    int py() {
        return (height - PH) / 2;
    }

    abstract void draw(DrawContext ctx, int mx, int my);

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        zones.clear();
        ctx.fill(0, 0, width, height, 0x90000000);
        Theme.shadow(ctx, px(), py(), PW, PH, 1f);
        Theme.round(ctx, px(), py(), PW, PH, 8, Theme.menuBg());
        ctx.fillGradient(px() + 3, py() + 3, px() + PW - 3, py() + 24, Theme.fade(Theme.accent(), 0.22f), 0);
        ctx.drawText(textRenderer, "§l" + heading, px() + 10, py() + 9, Theme.accent(), false);
        draw(ctx, mx, my);
        button(ctx, "✕", px() + PW - 24, py() + 4, 18, mx, my, this::close);
        super.render(ctx, mx, my, delta);
    }

    void button(DrawContext ctx, String label, int x, int y, int w, int mx, int my, Runnable action) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 18;
        Theme.round(ctx, x, y, w, 18, 5, Theme.CARD);
        if (hover) Theme.round(ctx, x, y, w, 18, 5, Theme.fade(Theme.accent(), 0.3f));
        ctx.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + 5, Theme.TEXT, false);
        zones.add(new Zone(x, y, w, 18, action));
    }

    void area(int x, int y, int w, int h, Runnable action) {
        zones.add(new Zone(x, y, w, h, action));
    }

    void label(DrawContext ctx, String text, int x, int y, int color) {
        ctx.drawText(textRenderer, text, x, y, color, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            for (Zone z : new ArrayList<>(zones)) {
                if (click.x() >= z.x() && click.x() < z.x() + z.w() && click.y() >= z.y() && click.y() < z.y() + z.h()) {
                    z.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        AzureVisuals.config.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
