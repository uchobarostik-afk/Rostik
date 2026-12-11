package dev.azure.visuals;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;

/** Library of capes built into the mod. */
class CapeScreen extends PanelScreen {
    private static final int PAGE = 12;
    private int page;

    CapeScreen(Screen parent) {
        super("Бібліотека плащів", parent);
    }

    @Override
    void draw(DrawContext ctx, int mx, int my) {
        Config c = AzureVisuals.config;
        int cols = 6;
        int pages = (Capes.LIBRARY.length + PAGE - 1) / PAGE;
        page = Math.max(0, Math.min(page, pages - 1));
        for (int n = 0; n < PAGE && page * PAGE + n < Capes.LIBRARY.length; n++) {
            int i = page * PAGE + n;
            int x = px() + 12 + (n % cols) * 46;
            int y = py() + 32 + (n / cols) * 62;
            boolean chosen = Capes.LIBRARY[i].equals(c.capeChoice);
            boolean hover = mx >= x && mx < x + 42 && my >= y && my < y + 58;
            Theme.round(ctx, x, y, 42, 58, 5, chosen ? Theme.fade(Theme.accent(), 0.45f) : hover ? 0xFF1F2736 : Theme.CARD);
            Identifier id = Capes.library(Capes.LIBRARY[i]);
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x + 9, y + 3, 1f, 1f, 24, 38, 10, 16, 64, 32);
            String name = textRenderer.trimToWidth(Capes.LIBRARY_NAMES[i], 40);
            label(ctx, name, x + 21 - textRenderer.getWidth(name) / 2, y + 44, Theme.TEXT);
            String key = Capes.LIBRARY[i];
            area(x, y, 42, 58, () -> {
                c.capeChoice = key;
                c.save();
                Extras.notify("Плащ обрано: " + name);
            });
        }
        button(ctx, "‹", px() + 232, py() + 158, 20, mx, my, () -> page = Math.max(0, page - 1));
        label(ctx, (page + 1) + "/" + pages, px() + 255, py() + 163, Theme.TEXT);
        button(ctx, "›", px() + 274, py() + 158, 20, mx, my, () -> page = Math.min(pages - 1, page + 1));
        button(ctx, "Редактор", px() + 232, py() + 178, 58, mx, my, () -> client.setScreen(new CapeEditorScreen(this)));
        button(ctx, "Без плаща", px() + 12, py() + 198, 70, mx, my, () -> {
            c.capeChoice = "";
            c.save();
        });
        button(ctx, "Анімація: " + Capes.ANIM_NAMES[Math.floorMod(c.capeAnim, 3)], px() + 148, py() + 198, 140, mx, my,
                () -> c.capeAnim = (c.capeAnim + 1) % 3);
        button(ctx, "Оновити", px() + 86, py() + 198, 56, mx, my, Capes::refresh);
        label(ctx, "Інші гравці з модом побачать твій плащ, якщо", px() + 12, py() + 158, Theme.MUTED);
        label(ctx, "в capes.json (репозиторій) є рядок: \"Нік\": \"azure\"", px() + 12, py() + 170, Theme.MUTED);
        label(ctx, "Своя картинка: config/azurevisuals/cape.png", px() + 12, py() + 182, Theme.MUTED);
        label(ctx, "Обрано: " + (c.capeChoice.isEmpty() ? "нічого" : c.capeChoice), px() + 150, py() + 9, Theme.MUTED);
    }
}
