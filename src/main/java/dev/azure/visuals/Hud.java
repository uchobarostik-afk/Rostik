package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;

public final class Hud {
    static final int BG = 0xC00D1117;
    static final int ACCENT = 0xFF38BDF8;
    static final int TEXT = 0xFFE6EDF3;

    private static LivingEntity target;
    private static int targetTicks;
    private static float shownHealth;

    static void setTarget(LivingEntity entity) {
        if (target != entity) shownHealth = entity.getHealth() / entity.getMaxHealth();
        target = entity;
        targetTicks = 80;
    }

    static void tick(MinecraftClient client) {
        if (target == null) return;
        if (client.world == null || target.isRemoved() || --targetTicks <= 0) target = null;
    }

    private static void panel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, BG);
        ctx.fill(x, y, x + 2, y + h, ACCENT);
    }

    private static void line(DrawContext ctx, TextRenderer font, String s, int x, int y) {
        panel(ctx, x, y, font.getWidth(s) + 10, 13);
        ctx.drawText(font, s, x + 6, y + 3, TEXT, true);
    }

    static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        Config c = AzureVisuals.config;
        TextRenderer font = mc.textRenderer;
        int y = 6;

        if (c.watermark) {
            line(ctx, font, "Azure Visuals | " + mc.player.getName().getString(), 6, y);
            y += 16;
        }
        if (c.info) {
            PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                    : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            line(ctx, font, "FPS " + mc.getCurrentFps() + " | Ping " + ping + " ms", 6, y);
            y += 16;
            line(ctx, font, String.format("XYZ %d %d %d", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()), 6, y);
            y += 16;
        }
        if (c.effects) {
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                int sec = e.getDuration() / 20;
                String time = e.isInfinite() ? "∞" : String.format("%d:%02d", sec / 60, sec % 60);
                line(ctx, font, e.getEffectType().value().getName().getString()
                        + " " + (e.getAmplifier() + 1) + "  " + time, 6, y);
                y += 15;
            }
        }
        if (c.armor) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            int x = ctx.getScaledWindowWidth() / 2 + 96;
            int ay = ctx.getScaledWindowHeight() - 30;
            for (EquipmentSlot slot : slots) {
                ItemStack stack = mc.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                ctx.fill(x, ay, x + 20, ay + 28, BG);
                ctx.drawItem(stack, x + 2, ay + 2);
                if (stack.isDamageable()) {
                    int pct = 100 * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
                    ctx.drawCenteredTextWithShadow(font, pct + "%", x + 10, ay + 19, TEXT);
                }
                x += 22;
            }
        }
        if (c.targetHud && target != null) {
            int x = ctx.getScaledWindowWidth() / 2 + 20;
            int ty = ctx.getScaledWindowHeight() / 2 + 20;
            float health = Math.max(0f, Math.min(1f, target.getHealth() / target.getMaxHealth()));
            shownHealth += (health - shownHealth) * 0.15f;
            panel(ctx, x, ty, 140, 36);
            ctx.drawText(font, font.trimToWidth(target.getName().getString(), 128), x + 8, ty + 6, TEXT, true);
            ctx.drawText(font, String.format("HP %.1f", target.getHealth()), x + 8, ty + 17, ACCENT, true);
            ctx.fill(x + 8, ty + 28, x + 132, ty + 32, 0xFF273244);
            ctx.fill(x + 8, ty + 28, x + 8 + (int) (124 * shownHealth), ty + 32, ACCENT);
        }
    }

    static void crosshair(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.options.getPerspective().isFirstPerson()) return;
        int x = ctx.getScaledWindowWidth() / 2;
        int y = ctx.getScaledWindowHeight() / 2;
        ctx.fill(x - 6, y, x - 2, y + 1, ACCENT);
        ctx.fill(x + 3, y, x + 7, y + 1, ACCENT);
        ctx.fill(x, y - 6, x + 1, y - 2, ACCENT);
        ctx.fill(x, y + 3, x + 1, y + 7, ACCENT);
    }
}
