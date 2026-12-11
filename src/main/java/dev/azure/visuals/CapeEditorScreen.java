package dev.azure.visuals;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/** Draws a 10x16 cape and saves it as config/azurevisuals/cape.png. */
class CapeEditorScreen extends PanelScreen {
    private static final int W = 10, H = 16, CELL = 11;
    private static final int[] PALETTE = {
            0xFF38BDF8, 0xFF1E3A8A, 0xFFA78BFA, 0xFF6D28D9, 0xFFF472B6, 0xFFEF4444, 0xFFFB923C, 0xFFFFD84A,
            0xFF4ADE80, 0xFF166534, 0xFFFFFFFF, 0xFF9CA3AF, 0xFF374151, 0xFF111111, 0xFF7C2D12, 0xFF86EFAC};
    private final int[] cells = new int[W * H];
    private int color = PALETTE[0];

    CapeEditorScreen(Screen parent) {
        super("Редактор плаща", parent);
        for (int i = 0; i < cells.length; i++) cells[i] = 0xFF1F2A44;
        load(AzureVisuals.config.capeChoice.isEmpty() ? "azure" : AzureVisuals.config.capeChoice);
    }

    private void load(String name) {
        int[] source = Capes.pixels(name);
        if (source == null) return;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) cells[y * W + x] = source[(1 + y) * 64 + 1 + x] | 0xFF000000;
        }
    }

    private int gx() {
        return px() + 12;
    }

    private int gy() {
        return py() + 32;
    }

    private void paint(double mx, double my, int value) {
        int cx = (int) ((mx - gx()) / CELL);
        int cy = (int) ((my - gy()) / CELL);
        if (mx >= gx() && my >= gy() && cx >= 0 && cx < W && cy >= 0 && cy < H) cells[cy * W + cx] = value;
    }

    private void save() {
        try {
            BufferedImage image = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    int c = cells[y * W + x];
                    image.setRGB(1 + x, 1 + y, c);
                    image.setRGB(12 + x, 1 + y, darker(c));
                }
                image.setRGB(0, 1 + y, cells[y * W]);
                image.setRGB(11, 1 + y, cells[y * W + W - 1]);
                image.setRGB(22, 1 + y, darker(cells[y * W + W - 1]));
            }
            for (int x = 0; x < W; x++) {
                image.setRGB(1 + x, 0, cells[x]);
                image.setRGB(11 + x, 0, cells[(H - 1) * W + x]);
            }
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("azurevisuals");
            Files.createDirectories(dir);
            javax.imageio.ImageIO.write(image, "png", new File(dir.resolve("cape.png").toString()));
            AzureVisuals.config.capeChoice = "";
            AzureVisuals.config.showCapes = true;
            Capes.refresh();
            Extras.notify("Плащ збережено");
        } catch (Exception e) {
            Extras.notify("Не вдалося зберегти плащ");
        }
    }

    private static int darker(int c) {
        int r = (c >> 16 & 255) * 55 / 100;
        int g = (c >> 8 & 255) * 55 / 100;
        int b = (c & 255) * 55 / 100;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    @Override
    void draw(DrawContext ctx, int mx, int my) {
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int c = cells[y * W + x];
                int sx = gx() + x * CELL;
                int sy = gy() + y * CELL;
                ctx.fill(sx, sy, sx + CELL - 1, sy + CELL - 1, c == 0 ? 0xFF2A2A2A : c);
            }
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = px() + 140 + (i % 8) * 18;
            int sy = py() + 32 + (i / 8) * 18;
            ctx.fill(sx - 1, sy - 1, sx + 17, sy + 17, PALETTE[i] == color ? 0xFFFFFFFF : 0xFF000000);
            ctx.fill(sx, sy, sx + 16, sy + 16, PALETTE[i]);
            int value = PALETTE[i];
            area(sx, sy, 16, 16, () -> color = value);
        }
        label(ctx, "ЛКМ: малювати   ПКМ: стерти", px() + 140, py() + 72, Theme.MUTED);
        button(ctx, "Взяти з бібліотеки", px() + 140, py() + 90, 150, mx, my,
                () -> load(AzureVisuals.config.capeChoice.isEmpty() ? "azure" : AzureVisuals.config.capeChoice));
        button(ctx, "Заповнити кольором", px() + 140, py() + 112, 150, mx, my, () -> {
            for (int i = 0; i < cells.length; i++) cells[i] = color;
        });
        button(ctx, "Зберегти як мій плащ", px() + 140, py() + 134, 150, mx, my, this::save);
        label(ctx, "Файл: config/azurevisuals/cape.png", px() + 140, py() + 160, Theme.MUTED);
        label(ctx, "Бачиш лише ти, поки друг не додасть", px() + 140, py() + 174, Theme.MUTED);
        label(ctx, "твою картинку в capes.json.", px() + 140, py() + 186, Theme.MUTED);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        paint(click.x(), click.y(), click.button() == 1 ? 0 : color);
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        paint(click.x(), click.y(), click.button() == 1 ? 0 : color);
        return true;
    }
}
