package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Particles that fly away from whatever the player hits. */
final class HitParticles {
    /** Index of the player's own drawing. New entries go after it so saved settings keep their meaning. */
    static final int CUSTOM = 12;
    /** From this index on the particles are drawn shapes made by the mod (they support opacity). */
    static final int SHAPE_FIRST = 20;
    static final String[] NAMES = {"Кольорові", "Сердечка", "Крити", "Магія", "Полум'я", "Синє полум'я",
            "Іскри Краю", "Зелені", "Ноти", "Тотем", "Сакура", "Сніг", "Свій малюнок",
            "Електро", "Сяйво", "Душі", "Відьомські", "Гнів", "Феєрверк", "Лава",
            "Зірка", "Ромб", "Коло", "Хрестик", "Іскра", "Кільце", "Серце (форма)"};
    static final String[] AMOUNTS = {"Мало", "Середньо", "Багато"};
    static final String[] COLOR_NAMES = {"Як акцент", "Білий", "Червоний", "Помаранчевий", "Жовтий", "Зелений", "Блакитний",
            "Синій", "Фіолетовий", "Рожевий"};
    private static final int[] COLORS = {0, 0xFFFFFF, 0xFF4D4D, 0xFB923C, 0xFFD84A, 0x4ADE80, 0x38BDF8, 0x3B6CF6, 0xA78BFA,
            0xF472B6};
    private static final Identifier ID = Identifier.of("azurevisuals", "custom_particle");
    private static final Identifier SHAPE_ID = Identifier.of("azurevisuals", "shape_particle");
    private static final int SHAPE_SIZE = 16;

    private record Sprite(double x, double y, double z, double vx, double vy, double vz, long born) {
    }

    private static final List<Sprite> SPRITES = new ArrayList<>();
    private static NativeImageBackedTexture texture, shapeTexture;
    private static int textureSize;
    private static boolean dirty = true;
    private static long shapeKey = -1;

    /** Color chosen for the particles, as RGB. */
    static int rgb() {
        int index = Math.floorMod(AzureVisuals.config.particleColor, COLORS.length);
        return index == 0 ? Theme.rgb() : COLORS[index];
    }

    private static int alphaPercent() {
        return Math.max(10, Math.min(100, AzureVisuals.config.particleAlpha));
    }

    static boolean isSprite(int type) {
        return type == CUSTOM || type >= SHAPE_FIRST;
    }

    /** Makes sure the drawing matches the chosen grid size. */
    static int[] pixels() {
        Config c = AzureVisuals.config;
        if (c.drawSize != 8 && c.drawSize != 16 && c.drawSize != 32) c.drawSize = 8;
        if (c.drawing == null || c.drawing.length != c.drawSize * c.drawSize) c.drawing = new int[c.drawSize * c.drawSize];
        return c.drawing;
    }

    static void markDirty() {
        dirty = true;
        shapeKey = -1;
    }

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
            case 13 -> ParticleTypes.ELECTRIC_SPARK;
            case 14 -> ParticleTypes.GLOW;
            case 15 -> ParticleTypes.SOUL;
            case 16 -> ParticleTypes.WITCH;
            case 17 -> ParticleTypes.ANGRY_VILLAGER;
            case 18 -> ParticleTypes.FIREWORK;
            case 19 -> ParticleTypes.LAVA;
            default -> new DustParticleEffect(rgb(), 0.8f);
        };
    }

    static void spawn(LivingEntity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Config c = AzureVisuals.config;
        int type = Math.floorMod(c.particleType, NAMES.length);
        int amount = c.economy ? 4 : new int[]{5, 12, 24}[Math.floorMod(c.particleAmount, 3)];
        double y = e.getY() + e.getHeight() * 0.6;
        if (isSprite(type)) {
            int count = type == CUSTOM ? Math.max(3, amount / 3) : Math.max(4, amount / 2);
            int limit = type == CUSTOM ? 12 : 28;
            for (int i = 0; i < count; i++) {
                SPRITES.add(new Sprite(e.getX(), y, e.getZ(), random(3), Math.random() * 3 + 0.5, random(3),
                        System.currentTimeMillis()));
            }
            while (SPRITES.size() > limit) SPRITES.remove(0);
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

    private static void bake(MinecraftClient mc) {
        int[] pixels = pixels();
        int size = AzureVisuals.config.drawSize;
        int alpha = alphaPercent();
        if (texture == null || textureSize != size) {
            if (texture != null) texture.close();
            texture = new NativeImageBackedTexture("azurevisuals_custom", size, size, true);
            mc.getTextureManager().registerTexture(ID, texture);
            textureSize = size;
        }
        for (int i = 0; i < pixels.length; i++) {
            int a = (pixels[i] >>> 24) * alpha / 100;
            texture.getImage().setColorArgb(i % size, i / size, (a << 24) | (pixels[i] & 0xFFFFFF));
        }
        texture.upload();
        dirty = false;
    }

    /** Draws the chosen shape into a small texture in the chosen color and opacity. */
    private static void bakeShape(MinecraftClient mc, int shape, int rgb, int alpha) {
        long key = ((long) shape << 40) ^ ((long) rgb << 8) ^ alpha;
        if (key == shapeKey && shapeTexture != null) return;
        if (shapeTexture == null) {
            shapeTexture = new NativeImageBackedTexture("azurevisuals_shape", SHAPE_SIZE, SHAPE_SIZE, true);
            mc.getTextureManager().registerTexture(SHAPE_ID, shapeTexture);
        }
        int a = alpha * 255 / 100;
        for (int y = 0; y < SHAPE_SIZE; y++) {
            for (int x = 0; x < SHAPE_SIZE; x++) {
                double nx = (x + 0.5 - SHAPE_SIZE / 2.0) / (SHAPE_SIZE / 2.0);
                double ny = (y + 0.5 - SHAPE_SIZE / 2.0) / (SHAPE_SIZE / 2.0);
                int argb = inside(shape, nx, ny) ? (a << 24) | (rgb & 0xFFFFFF) : 0;
                shapeTexture.getImage().setColorArgb(x, y, argb);
            }
        }
        shapeTexture.upload();
        shapeKey = key;
    }

    /** Whether the point (-1..1, -1..1) is inside the shape. Shape 0 is the first of the drawn shapes. */
    private static boolean inside(int shape, double nx, double ny) {
        double r = Math.sqrt(nx * nx + ny * ny);
        switch (shape) {
            case 0: { // star
                double sector = Math.PI * 2 / 5;
                double angle = Math.atan2(ny, nx) + Math.PI / 2;
                double phase = ((angle % sector) + sector) % sector;
                double edge = 0.95 - (0.95 - 0.42) * (Math.min(phase, sector - phase) / (sector / 2));
                return r <= edge;
            }
            case 1: // diamond
                return Math.abs(nx) + Math.abs(ny) <= 0.9;
            case 2: // circle
                return r <= 0.85;
            case 3: // cross
                return (Math.abs(nx) < 0.24 && Math.abs(ny) < 0.9) || (Math.abs(ny) < 0.24 && Math.abs(nx) < 0.9);
            case 4: // four-point spark
                return Math.sqrt(Math.abs(nx)) + Math.sqrt(Math.abs(ny)) <= 1.0;
            case 5: // ring
                return r >= 0.55 && r <= 0.9;
            default: { // heart
                double x = nx * 1.25;
                double y = -ny * 1.25 + 0.25;
                double v = x * x + y * y - 1;
                return v * v * v - x * x * y * y * y <= 0;
            }
        }
    }

    static void render(DrawContext ctx, MinecraftClient mc) {
        long now = System.currentTimeMillis();
        SPRITES.removeIf(s -> now - s.born() > 1000);
        if (SPRITES.isEmpty()) return;
        Config c = AzureVisuals.config;
        int type = Math.floorMod(c.particleType, NAMES.length);
        if (!isSprite(type)) return;
        Identifier id;
        int size;
        if (type == CUSTOM) {
            if (dirty || texture == null || textureSize != c.drawSize) bake(mc);
            id = ID;
            size = textureSize;
        } else {
            bakeShape(mc, type - SHAPE_FIRST, rgb(), alphaPercent());
            id = SHAPE_ID;
            size = SHAPE_SIZE;
        }
        for (Sprite s : SPRITES) {
            double t = (now - s.born()) / 1000.0;
            float[] p = Projection.project(mc, s.x() + s.vx() * t, s.y() + s.vy() * t - 4 * t * t,
                    s.z() + s.vz() * t, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
            if (p == null) continue;
            int span = (int) (Math.max(8, Math.min(48, Math.round(p[2] * 0.36f))) * (1.0 - t * 0.6));
            if (span < 2) continue;
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, (int) p[0] - span / 2, (int) p[1] - span / 2, 0f, 0f,
                    span, span, size, size, size, size);
        }
    }
}
