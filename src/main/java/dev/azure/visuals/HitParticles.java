package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.ArrayList;
import java.util.List;

/** Particles that fly away from whatever the player hits. */
final class HitParticles {
    static final String[] NAMES = {"Кольорові", "Сердечка", "Крити", "Магія", "Полум'я", "Синє полум'я",
            "Іскри Краю", "Зелені", "Ноти", "Тотем", "Сакура", "Сніг", "Свій малюнок"};
    static final String[] AMOUNTS = {"Мало", "Середньо", "Багато"};

    private record Sprite(double x, double y, double z, double vx, double vy, double vz, long born) {
    }

    private static final List<Sprite> SPRITES = new ArrayList<>();

    private static ParticleEffect effect(int type) {
        return switch (type) {
            case 1 -> ParticleTypes.HEART;
            case 2 -> ParticleTypes.CRIT;
            case 3 -> ParticleTypes.ENCHANTED_HIT;
            case 4 -> ParticleTypes.FLAME;
            case 5 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 6 -> ParticleTypes.END_ROD;
            case 7 -> ParticleTypes.HAPPY_VILLAGER;
            case 8 -> ParticleTypes.NOTE;
            case 9 -> ParticleTypes.TOTEM_OF_UNDYING;
            case 10 -> ParticleTypes.CHERRY_LEAVES;
            case 11 -> ParticleTypes.SNOWFLAKE;
            default -> new DustParticleEffect(Theme.rgb(), 0.8f);
        };
    }

    static void spawn(LivingEntity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Config c = AzureVisuals.config;
        int type = Math.floorMod(c.particleType, NAMES.length);
        int amount = c.economy ? 4 : new int[]{5, 12, 24}[Math.floorMod(c.particleAmount, 3)];
        double y = e.getY() + e.getHeight() * 0.6;
        if (type == NAMES.length - 1) {
            for (int i = 0; i < Math.max(3, amount / 2); i++) {
                SPRITES.add(new Sprite(e.getX(), y, e.getZ(), random(3), Math.random() * 3 + 0.5, random(3),
                        System.currentTimeMillis()));
            }
            while (SPRITES.size() > 24) SPRITES.remove(0);
            return;
        }
        ParticleEffect particle = effect(type);
        for (int i = 0; i < amount; i++) {
            mc.world.addParticleClient(particle,
                    e.getX() + random(0.6), y + random(0.8), e.getZ() + random(0.6),
                    random(0.4), Math.random() * 0.25, random(0.4));
        }
    }

    private static double random(double spread) {
        return (Math.random() - 0.5) * spread;
    }

    static void render(DrawContext ctx, MinecraftClient mc) {
        long now = System.currentTimeMillis();
        SPRITES.removeIf(s -> now - s.born() > 1000);
        int[] pixels = AzureVisuals.config.drawing;
        if (pixels == null || pixels.length != 64) return;
        for (Sprite s : SPRITES) {
            double t = (now - s.born()) / 1000.0;
            float[] p = Projection.project(mc, s.x() + s.vx() * t, s.y() + s.vy() * t - 4 * t * t,
                    s.z() + s.vz() * t, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
            if (p == null) continue;
            int cell = Math.max(1, Math.min(6, Math.round(p[2] * 0.045f)));
            int left = (int) p[0] - cell * 4;
            int top = (int) p[1] - cell * 4;
            float alpha = (float) Math.min(1.0, (1.0 - t) * 3);
            for (int i = 0; i < 64; i++) {
                if (pixels[i] == 0) continue;
                int px = left + (i % 8) * cell;
                int py = top + (i / 8) * cell;
                ctx.fill(px, py, px + cell, py + cell, Theme.fade(pixels[i], alpha));
            }
        }
    }
}
