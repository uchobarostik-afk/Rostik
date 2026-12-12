package dev.azure.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

public final class Theme {
    static final String[] NAMES = {"Блакитний", "Фіолетовий", "Рожевий", "Зелений", "Помаранчевий", "Свій (RGB)", "Веселка", "Бірюзовий", "Червоний", "Золотий", "М'ятний"};
    private static final int[] COLORS = {0x38BDF8, 0xA78BFA, 0xF472B6, 0x4ADE80, 0xFB923C};
    private static final int[] EXTRA = {0x2DD4BF, 0xEF4444, 0xFACC15, 0x86EFAC};
    static final int CUSTOM = 5;
    static final int BG = 0xC00D1117;
    static final int CARD = 0xFF161B26;
    static final int TEXT = 0xFFE6EDF3;
    static final int MUTED = 0xFF8B98AD;

    static final String[] MENU_NAMES = {"Темна", "Чорна", "Нічна синя", "Фіолетова", "Бордова", "Смарагдова", "Графіт", "Океан", "Темне золото", "Сірий туман"};
    private static final int[] MENU_BG = {0xF50D1117, 0xF5000000, 0xF50B1530, 0xF5170F2E, 0xF51A0B16, 0xF5071A14, 0xF5202226, 0xF5061A24, 0xF5201A08, 0xF52A2D33};

    static int menuBg() {
        return MENU_BG[Math.floorMod(AzureVisuals.config.menuTheme, MENU_BG.length)];
    }

    static int rgb() {
        Config c = AzureVisuals.config;
        int i = Math.floorMod(c.accent, NAMES.length);
        if (i < COLORS.length) return COLORS[i];
        if (i >= 7) return EXTRA[i - 7];
        if (i == 5) return (c.red & 255) << 16 | (c.green & 255) << 8 | (c.blue & 255);
        float hue = (System.currentTimeMillis() % 6000L) / 6000f;
        return MathHelper.hsvToRgb(hue, 0.65f, 1f) & 0xFFFFFF;
    }

    static int accent() {
        return 0xFF000000 | rgb();
    }

    static int fade(int argb, float alpha) {
        int a = (int) ((argb >>> 24) * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** Health bar color: green when full, yellow around half, red when almost empty. Returns ARGB. */
    static int hp(float part) {
        float f = Math.max(0f, Math.min(1f, part));
        int from, to;
        float t;
        if (f >= 0.5f) {
            from = 0xFACC15;
            to = 0x4ADE80;
            t = (f - 0.5f) * 2f;
        } else {
            from = 0xEF4444;
            to = 0xFACC15;
            t = f * 2f;
        }
        int r = (int) (((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
        int g = (int) (((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
        int b = (int) ((from & 255) + ((to & 255) - (from & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Chat color code that matches {@link #hp(float)}, for text lines. */
    static String hpCode(float part) {
        return part > 0.6f ? "§a" : part > 0.3f ? "§e" : "§c";
    }

    static float ease(float t) {
        float u = 1f - Math.max(0f, Math.min(1f, t));
        return 1f - u * u * u;
    }

    /** Rectangle with rounded corners. */
    static void round(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            ctx.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        ctx.fill(x, y + r, x + w, y + h - r, color);
    }

    static void shadow(DrawContext ctx, int x, int y, int w, int h, float alpha) {
        for (int i = 4; i > 0; i -= 2) {
            round(ctx, x - i, y - i + 2, w + i * 2, h + i * 2, 8 + i, fade(0x18000000, alpha));
        }
    }
}
