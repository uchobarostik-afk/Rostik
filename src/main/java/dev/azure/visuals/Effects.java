package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;

public final class Effects {
    private static boolean wasOnGround = true;
    private static boolean wasDead;
    private static int age;

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(rgb, size);
    }

    static void hit(LivingEntity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        DustParticleEffect d = dust(Theme.rgb(), 0.8f);
        for (int i = 0; i < (AzureVisuals.config.economy ? 6 : 14); i++) {
            mc.world.addParticleClient(d,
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

        boolean dead = p.getHealth() <= 0;
        if (c.deathPoint && dead && !wasDead) {
            c.waypoints.removeIf(w -> "Смерть".equals(w.name) && Waypoints.world(mc).equals(w.world));
            Waypoints.add(mc, "Смерть", p.getBlockX(), p.getBlockY(), p.getBlockZ());
        }
        wasDead = dead;

        boolean onGround = p.isOnGround();
        if (!c.economy && c.jumpCircle && wasOnGround && !onGround && p.getVelocity().y > 0) {
            ring(mc, p.getX(), p.getY() + 0.05, p.getZ(), 0.9, 36, dust(Theme.rgb(), 0.8f));
        }
        wasOnGround = onGround;

        boolean thirdPerson = !mc.options.getPerspective().isFirstPerson();
        double dx = p.getX() - p.lastX;
        double dz = p.getZ() - p.lastZ;
        if (!c.economy && c.trail && age % 2 == 0 && thirdPerson && dx * dx + dz * dz > 0.001) {
            mc.world.addParticleClient(dust(Theme.rgb(), 0.8f), p.getX(), p.getY() + 0.1, p.getZ(), 0, 0, 0);
        }
        if (!c.economy && c.chinaHat && thirdPerson && !p.isInvisible() && age % 4 == 0) {
            double top = p.getY() + p.getHeight() + 0.05;
            for (int level = 0; level < 4; level++) {
                ring(mc, p.getX(), top + (3 - level) * 0.09, p.getZ(), 0.12 + level * 0.15, 6 + level * 4, dust(Theme.rgb(), 0.4f));
            }
        }
        // only friends that are already visible on screen get a ring
        if (c.friendRing && age % 4 == 0) {
            for (PlayerEntity other : mc.world.getPlayers()) {
                if (other == p || other.isInvisible() || !c.isFriend(other.getName().getString()) || !p.canSee(other)) continue;
                ring(mc, other.getX(), other.getY() + other.getHeight() + 0.45, other.getZ(), 0.35, 14, dust(0x4ADE80, 0.7f));
            }
        }
        if (c.waypointBeam && age % 10 == 0) {
            for (Config.Waypoint w : Waypoints.here(mc)) {
                double wx = w.x + 0.5 - p.getX();
                double wz = w.z + 0.5 - p.getZ();
                if (!w.pinned || wx * wx + wz * wz > 64 * 64) continue;
                for (double h = 0; h < 8; h += 0.8) {
                    mc.world.addParticleClient(dust(Theme.rgb(), 1.0f), w.x + 0.5, w.y + h, w.z + 0.5, 0, 0, 0);
                }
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
