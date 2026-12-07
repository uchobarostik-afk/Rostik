package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;

public final class Effects {
    private static final DustParticleEffect BLUE = new DustParticleEffect(0x38BDF8, 0.8f);
    private static final DustParticleEffect SMALL = new DustParticleEffect(0x7DD3FC, 0.4f);

    private static boolean wasOnGround = true;
    private static int age;

    static void hit(LivingEntity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        for (int i = 0; i < 25; i++) {
            mc.world.addParticleClient(BLUE,
                    e.getX() + (Math.random() - 0.5) * 1.2,
                    e.getY() + Math.random() * e.getHeight(),
                    e.getZ() + (Math.random() - 0.5) * 1.2,
                    0, 0, 0);
        }
    }

    static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.isPaused()) return;
        Config c = AzureVisuals.config;
        age++;

        boolean onGround = p.isOnGround();
        if (c.jumpCircle && wasOnGround && !onGround && p.getVelocity().y > 0) {
            ring(mc, p.getX(), p.getY() + 0.05, p.getZ(), 0.9, 36, BLUE);
        }
        wasOnGround = onGround;

        boolean thirdPerson = !mc.options.getPerspective().isFirstPerson();
        double dx = p.getX() - p.lastX;
        double dz = p.getZ() - p.lastZ;
        if (c.trail && thirdPerson && dx * dx + dz * dz > 0.001) {
            mc.world.addParticleClient(BLUE, p.getX(), p.getY() + 0.1, p.getZ(), 0, 0, 0);
        }
        if (c.chinaHat && thirdPerson && age % 3 == 0) {
            double top = p.getY() + p.getHeight() + 0.05;
            for (int level = 0; level < 4; level++) {
                ring(mc, p.getX(), top + (3 - level) * 0.09, p.getZ(), 0.12 + level * 0.15, 8 + level * 6, SMALL);
            }
        }
    }

    private static void ring(MinecraftClient mc, double x, double y, double z, double radius, int points, DustParticleEffect dust) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            mc.world.addParticleClient(dust, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 0, 0, 0);
        }
    }
}
