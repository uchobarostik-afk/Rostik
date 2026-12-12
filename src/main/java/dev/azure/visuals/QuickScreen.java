package dev.azure.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;

/** Small panel with the main switches, opened by one key. */
class QuickScreen extends PanelScreen {
    private static final String[][] ITEMS = {
            {"Мінікарта", "minimap"}, {"Радар мобів", "mapMobs"}, {"Target HUD", "targetHud"}, {"Броня", "armor"},
            {"Координати", "coords"}, {"FPS і пінг", "fps"}, {"Ефекти", "effects"}, {"Клавіші", "keystrokes"},
            {"Нотатки", "notesOn"}, {"Міцність", "durabilityHud"}, {"Таймери", "userTimers"}, {"Лог підбору", "pickupLog"},
            {"K/D", "killStats"}, {"Графік пінгу", "speedGraph"}, {"Плащі", "showCapes"}, {"Підказки крафтів", "recipeHints"},
            {"Зелені друзі", "friendGreen"}, {"Авто-спринт", "autoSprint"}};

    /** True while the panel waits for the new key for opening itself. */
    private boolean waitingKey;

    QuickScreen() {
        super("Швидкі налаштування", null);
    }

    @Override
    int ph() {
        return PH + 26;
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
        int by = py() + 32 + (ITEMS.length / 2) * 20 + 8;
        String keyName = AzureVisuals.quickKeyBinding == null ? "—"
                : AzureVisuals.quickKeyBinding.getBoundKeyLocalizedText().getString();
        String text = waitingKey ? "Натисни клавішу…  Esc — скасувати, Del — зняти" : "Клавіша панелі: " + keyName + "  (клік — змінити)";
        button(ctx, text, px() + 12, by, PW - 24, mx, my, () -> waitingKey = true);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (waitingKey) {
            waitingKey = false;
            KeyBinding target = AzureVisuals.quickKeyBinding;
            int key = input.key();
            if (target != null && key != GLFW.GLFW_KEY_ESCAPE) {
                target.setBoundKey(key == GLFW.GLFW_KEY_DELETE ? InputUtil.UNKNOWN_KEY : InputUtil.Type.KEYSYM.createFromCode(key));
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            return true;
        }
        if (input.key() == AzureVisuals.codeOf(AzureVisuals.quickKeyBinding)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
