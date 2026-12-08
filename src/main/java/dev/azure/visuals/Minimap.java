package dev.azure.visuals;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * Round smooth minimap. Block colors are scanned a few rows per tick, then drawn into a
 * high resolution circle centred on the player. The circle can be rotated on screen.
 */
public final class Minimap {
    static final int VIEW = 90;
    private static final int AREA = 128;          // scanned blocks per side
    private static final int ROWS_PER_TICK = 8;
    private static final int OUT = 256;           // texture resolution
    private static final float BLOCKS = 88f;      // blocks across the circle
    private static final int DARK = 0xFF11151C;

    private static final Identifier MAP = Identifier.of("azurevisuals", "minimap");
    private static final Identifier ME = Identifier.of("azurevisuals", "dot_me");
    private static final Identifier PIN = Identifier.of("azurevisuals", "dot_pin");
    private static final Identifier DOT = Identifier.of("azurevisuals", "dot_point");

    private static int[] front = new int[AREA * AREA];
    private static int[] back = new int[AREA * AREA];
    private static NativeImageBackedTexture map;
    private static boolean dots;
    private static int row, scanX, scanZ, frontX, frontZ;
    private static World scanned;
    private static boolean ready;

    static void tick(MinecraftClient mc) {
        if (!AzureVisuals.config.minimap || mc.world == null || mc.player == null) return;
        if (scanned != mc.world) {
            scanned = mc.world;
            ready = false;
            row = 0;
        }
        scan(mc);
        compose(mc);
    }

    private static void scan(MinecraftClient mc) {
        if (row == 0) {
            scanX = mc.player.getBlockX();
            scanZ = mc.player.getBlockZ();
        }
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int n = 0; n < ROWS_PER_TICK && row < AREA; n++, row++) {
            int z = scanZ - AREA / 2 + row;
            for (int col = 0; col < AREA; col++) {
                int x = scanX - AREA / 2 + col;
                int color = DARK;
                if (mc.world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) {
                    int y = surface(mc, pos, x, z);
                    pos.set(x, y, z);
                    BlockState state = mc.world.getBlockState(pos);
                    int rgb = state.getMapColor(mc.world, pos).color;
                    if (rgb != 0) {
                        float shade = 0.9f;
                        if (mc.world.getRegistryKey() != World.NETHER
                                && mc.world.getChunkManager().isChunkLoaded(x >> 4, (z - 1) >> 4)) {
                            int north = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z - 1) - 1;
                            shade = Math.max(0.7f, Math.min(1.1f, 0.9f + (y - north) * 0.07f));
                        }
                        int r = Math.min(255, (int) ((rgb >> 16 & 255) * shade));
                        int g = Math.min(255, (int) ((rgb >> 8 & 255) * shade));
                        int b = Math.min(255, (int) ((rgb & 255) * shade));
                        color = 0xFF000000 | r << 16 | g << 8 | b;
                    }
                }
                back[row * AREA + col] = color;
            }
        }
        if (row >= AREA) {
            int[] swap = front;
            front = back;
            back = swap;
            frontX = scanX;
            frontZ = scanZ;
            ready = true;
            row = 0;
        }
    }

    private static int surface(MinecraftClient mc, BlockPos.Mutable pos, int x, int z) {
        if (mc.world.getRegistryKey() != World.NETHER) {
            return mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
        }
        // the nether has a roof, so look for the floor near the player
        int start = mc.player.getBlockY() + 2;
        for (int y = start; y > start - 32; y--) {
            pos.set(x, y, z);
            if (!mc.world.getBlockState(pos).isAir()) return y;
        }
        return start - 32;
    }

    private static int cell(int x, int z) {
        if (x < 0 || z < 0 || x >= AREA || z >= AREA) return DARK;
        return front[z * AREA + x];
    }

    /** Blends the four nearest blocks so edges are not blocky. */
    private static int sample(float x, float z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        // sharpen the blend a little, so the picture stays readable
        float fx = Math.max(0f, Math.min(1f, (x - x0 - 0.5f) * 1.8f + 0.5f));
        float fz = Math.max(0f, Math.min(1f, (z - z0 - 0.5f) * 1.8f + 0.5f));
        int a = cell(x0, z0), b = cell(x0 + 1, z0), c = cell(x0, z0 + 1), d = cell(x0 + 1, z0 + 1);
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            float top = (a >> shift & 255) * (1 - fx) + (b >> shift & 255) * fx;
            float bottom = (c >> shift & 255) * (1 - fx) + (d >> shift & 255) * fx;
            result |= (int) (top * (1 - fz) + bottom * fz) << shift;
        }
        return result;
    }

    private static void compose(MinecraftClient mc) {
        if (!ready) return;
        if (map == null) {
            map = new NativeImageBackedTexture("azurevisuals_minimap", OUT, OUT, true);
            mc.getTextureManager().registerTexture(MAP, map);
        }
        float centerX = (float) (mc.player.getX() - frontX) + AREA / 2f - 0.5f;
        float centerZ = (float) (mc.player.getZ() - frontZ) + AREA / 2f - 0.5f;
        float radius = OUT / 2f;
        float scale = BLOCKS / OUT;
        int ring = Theme.rgb();
        for (int py = 0; py < OUT; py++) {
            float dy = py + 0.5f - radius;
            for (int px = 0; px < OUT; px++) {
                float dx = px + 0.5f - radius;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                int argb = 0;
                if (distance < radius) {
                    int rgb = distance > radius - 6 ? ring : sample(centerX + dx * scale, centerZ + dy * scale);
                    int alpha = (int) (255 * Math.min(1f, (radius - distance) / 1.5f));
                    argb = alpha << 24 | rgb;
                }
                map.getImage().setColorArgb(px, py, argb);
            }
        }
        map.upload();
    }

    private static float smooth(float edge) {
        return Math.max(0f, Math.min(1f, edge + 0.5f));
    }

    /** Anti-aliased dot with a white border, optionally with a view cone pointing up. */
    private static void createDot(MinecraftClient mc, Identifier id, int rgb, boolean cone) {
        int size = 64;
        NativeImageBackedTexture texture = new NativeImageBackedTexture(id.getPath(), size, size, true);
        float center = size / 2f;
        float outer = cone ? 11f : 28f;
        float inner = outer * 0.7f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x + 0.5f - center;
                float dy = y + 0.5f - center;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                int argb = 0;
                if (distance < outer + 0.5f) {
                    float mix = smooth(distance - inner);
                    int result = 0;
                    for (int shift = 0; shift <= 16; shift += 8) {
                        result |= (int) ((rgb >> shift & 255) * (1 - mix) + 255 * mix) << shift;
                    }
                    argb = (int) (255 * smooth(outer - distance)) << 24 | result;
                } else if (cone && dy < 0 && Math.abs(dx) < -dy * 0.65f && distance < center) {
                    int alpha = (int) (170 * (1f - (distance - outer) / (center - outer)));
                    argb = Math.max(0, alpha) << 24 | rgb;
                }
                texture.getImage().setColorArgb(x, y, argb);
            }
        }
        texture.upload();
        mc.getTextureManager().registerTexture(id, texture);
    }

    private static void image(DrawContext ctx, Identifier id, float x, float y, float angle, int size, int resolution) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().rotate(angle);
        ctx.getMatrices().translate(-size / 2f, -size / 2f);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, size, size,
                resolution, resolution, resolution, resolution);
        ctx.getMatrices().popMatrix();
    }

    static void render(DrawContext ctx, MinecraftClient mc, int x, int y) {
        if (!dots) {
            createDot(mc, ME, 0x2F80FF, true);
            createDot(mc, PIN, 0xFFC400, false);
            createDot(mc, DOT, 0x8B5CF6, false);
            dots = true;
        }
        float cx = x + VIEW / 2f;
        float cy = y + VIEW / 2f;
        boolean rotate = AzureVisuals.config.mapRotate;
        float yaw = mc.player.getYaw();
        // turns the north-up picture so that the view direction points up
        float angle = rotate ? (float) Math.toRadians(180f - yaw) : 0f;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);

        if (ready && map != null) image(ctx, MAP, cx, cy, angle, VIEW, OUT);
        else Theme.round(ctx, x, y, VIEW, VIEW, VIEW / 2, DARK);

        float pixelsPerBlock = VIEW / BLOCKS;
        float limit = VIEW / 2f - 6;
        for (Config.Waypoint w : Waypoints.here(mc)) {
            double dx = (w.x + 0.5 - mc.player.getX()) * pixelsPerBlock;
            double dz = (w.z + 0.5 - mc.player.getZ()) * pixelsPerBlock;
            double sx = dx * cos - dz * sin;
            double sy = dx * sin + dz * cos;
            double length = Math.sqrt(sx * sx + sy * sy);
            if (length > limit) {
                sx *= limit / length;
                sy *= limit / length;
            }
            image(ctx, w.pinned ? PIN : DOT, (float) (cx + sx), (float) (cy + sy), 0f, w.pinned ? 8 : 6, 64);
        }

        image(ctx, ME, cx, cy, rotate ? 0f : (float) Math.toRadians(yaw - 180f), 28, 64);

        String[] labels = {"Пн", "Сх", "Пд", "Зх"};
        double[][] directions = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        float rim = VIEW / 2f - 7;
        for (int i = 0; i < 4; i++) {
            double sx = directions[i][0] * cos - directions[i][1] * sin;
            double sy = directions[i][0] * sin + directions[i][1] * cos;
            ctx.drawCenteredTextWithShadow(mc.textRenderer, labels[i], Math.round((float) (cx + sx * rim)),
                    Math.round((float) (cy + sy * rim)) - 4, i == 0 ? 0xFFFF6B6B : 0xFFFFFFFF);
        }
    }
}
