package dev.azure.visuals;

import net.minecraft.client.gui.DrawContext;

import java.lang.reflect.Field;

/** Small panel with the main switches, opened by one key. */
class QuickScreen extends PanelScreen {
    private static final String[][] ITEMS = {
            {"Мінікарта", "minimap"}, {"Радар мобів", "mapMobs"}, {"Target HUD", "targetHud"}, {"Броня", "armor"},
            {"Координати", "coords"}, {"FPS і пінг", "fps"}, {"Ефекти", "effects"}, {"Клавіші", "keystrokes"},
            {"Нотатки", "notesOn"}, {"Міцність", "durabilityHud"}, {"Таймери", "userTimers"}, {"Лог підбору", "pickupLog"},
            {"K/D", "killStats"}, {"Графік пінгу", "speedGraph"}, {"Плащі", "showCapes"}, {"Підказки крафтів", "recipeHints"},
            {"Зелені друзі", "friendGreen"}, {"Авто-спринт", "autoSprint"}};

    QuickScreen() {
        super("Швидкі налаштування", null);
    }

    private static boolean get(String name) {
        try {
            Field f = Config.class.getField(name);
            return f.getBoolean(AzureVisuals.config);
        } catch (Exception e) {
            return false;
        }
    }

    private static void flip(String name) {
        try {
            Field f = Config.class.getField(name);
            f.setBoolean(AzureVisuals.config, !f.getBoolean(AzureVisuals.config));
        } catch (Exception ignored) {
        }
    }

    @Override
    void draw(DrawContext ctx, int mx, int my) {
        for (int i = 0; i < ITEMS.length; i++) {
            int x = px() + 12 + (i % 2) * 142;
            int y = py() + 32 + (i / 2) * 20;
            boolean on = get(ITEMS[i][1]);
            Theme.round(ctx, x, y, 136, 18, 5, on ? Theme.fade(Theme.accent(), 0.35f) : Theme.CARD);
            label(ctx, (on ? "§a● §r" : "§7○ §r") + ITEMS[i][0], x + 6, y + 5, Theme.TEXT);
            String key = ITEMS[i][1];
            area(x, y, 136, 18, () -> flip(key));
        }
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        if (input.key() == AzureVisuals.codeOf(AzureVisuals.quickKeyBinding)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
