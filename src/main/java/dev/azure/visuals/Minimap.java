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

/** North-up map. The terrain is scanned a few rows per tick to keep FPS stable. */
public final class Minimap {
    static final int VIEW = 80;
    private static final int TEX = 96;
    private static final int ROWS_PER_TICK = 8;
    private static final Identifier ID = Identifier.of("azurevisuals", "minimap");

    private static final int[] BUFFER = new int[TEX * TEX];
    private static NativeImageBackedTexture texture;
    private static int row;
    private static int scanX, scanZ, shownX, shownZ;
    private static World scanned;
    private static boolean ready;

    static void tick(MinecraftClient mc) {
        if (!AzureVisuals.config.minimap || mc.world == null || mc.player == null) return;
        if (scanned != mc.world) {
            scanned = mc.world;
            ready = false;
            row = 0;
        }
        if (row == 0) {
            scanX = mc.player.getBlockX();
            scanZ = mc.player.getBlockZ();
        }
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int n = 0; n < ROWS_PER_TICK && row < TEX; n++, row++) {
            int z = scanZ - TEX / 2 + row;
            int previous = Integer.MIN_VALUE;
            for (int col = 0; col < TEX; col++) {
                int x = scanX - TEX / 2 + col;
                int color = 0xFF11151C;
                if (mc.world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) {
                    int y = surface(mc, pos, x, z);
                    pos.set(x, y, z);
                    BlockState state = mc.world.getBlockState(pos);
                    int rgb = state.getMapColor(mc.world, pos).color;
                    if (rgb != 0) {
                        float shade = previous == Integer.MIN_VALUE || y == previous ? 0.9f : y > previous ? 1f : 0.75f;
                        int r = (int) ((rgb >> 16 & 255) * shade);
                        int g = (int) ((rgb >> 8 & 255) * shade);
                        int b = (int) ((rgb & 255) * shade);
                        color = 0xFF000000 | r << 16 | g << 8 | b;
                    }
                    previous = y;
                }
                BUFFER[row * TEX + col] = color;
            }
        }
        if (row >= TEX) {
            upload(mc);
            shownX = scanX;
            shownZ = scanZ;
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

    private static void upload(MinecraftClient mc) {
        if (texture == null) {
            texture = new NativeImageBackedTexture("azurevisuals_minimap", TEX, TEX, true);
            mc.getTextureManager().registerTexture(ID, texture);
        }
        for (int z = 0; z < TEX; z++) {
            for (int x = 0; x < TEX; x++) texture.getImage().setColorArgb(x, z, BUFFER[z * TEX + x]);
        }
        texture.upload();
    }

    static void render(DrawContext ctx, MinecraftClient mc, int x, int y) {
        Theme.round(ctx, x - 2, y - 2, VIEW + 4, VIEW + 4, 3, Theme.accent());
        ctx.fill(x, y, x + VIEW, y + VIEW, 0xFF11151C);
        int margin = (TEX - VIEW) / 2;
        if (ready) {
            int u = Math.max(0, Math.min(TEX - VIEW, margin + mc.player.getBlockX() - shownX));
            int v = Math.max(0, Math.min(TEX - VIEW, margin + mc.player.getBlockZ() - shownZ));
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ID, x, y, u, v, VIEW, VIEW, TEX, TEX);
        }
        int cx = x + VIEW / 2;
        int cy = y + VIEW / 2;
        int limit = VIEW / 2 - 3;
        for (Config.Waypoint w : Waypoints.here(mc)) {
            double dx = w.x + 0.5 - mc.player.getX();
            double dz = w.z + 0.5 - mc.player.getZ();
            double scale = Math.min(1.0, limit / Math.max(1.0, Math.max(Math.abs(dx), Math.abs(dz))));
            int px = cx + (int) (dx * scale);
            int py = cy + (int) (dz * scale);
            int size = w.pinned ? 3 : 2;
            ctx.fill(px - size, py - size, px + size, py + size, 0xFF000000);
            ctx.fill(px - size + 1, py - size + 1, px + size - 1, py + size - 1, w.pinned ? 0xFFFFD84A : Theme.accent());
        }
        double yaw = Math.toRadians(mc.player.getYaw());
        for (int i = 0; i <= 6; i++) {
            int px = cx + (int) Math.round(-Math.sin(yaw) * i);
            int py = cy + (int) Math.round(Math.cos(yaw) * i);
            ctx.fill(px, py, px + 1, py + 1, 0xFFFFFFFF);
        }
        ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFF5555);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, "Пн", cx, y + 2, 0xFFFFFFFF);
    }
}
