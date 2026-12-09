package dev.azure.visuals;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Shows config/azurevisuals/overlay.png on the screen (a cheat sheet, a note, a map). */
final class Overlay {
    private static final Identifier ID = Identifier.of("azurevisuals", "overlay");
    private static NativeImageBackedTexture texture;
    private static int imageW, imageH;
    private static boolean tried;

    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("azurevisuals").resolve("overlay.png");
    }

    /** Loads the picture. Returns a message for the user. */
    static String reload() {
        tried = true;
        Path path = file();
        if (!Files.exists(path)) {
            imageW = 0;
            return "Поклади overlay.png у папку config/azurevisuals";
        }
        try (InputStream in = Files.newInputStream(path)) {
            NativeImage source = NativeImage.read(in);
            int w = source.getWidth();
            int h = source.getHeight();
            if (w > 1024 || h > 1024) {
                source.close();
                return "Картинка завелика (максимум 1024x1024)";
            }
            if (texture != null) texture.close();
            texture = new NativeImageBackedTexture("azurevisuals_overlay", w, h, true);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) texture.getImage().setColorArgb(x, y, source.getColorArgb(x, y));
            }
            source.close();
            texture.upload();
            MinecraftClient.getInstance().getTextureManager().registerTexture(ID, texture);
            imageW = w;
            imageH = h;
            return "Картинку завантажено";
        } catch (Exception e) {
            imageW = 0;
            return "Не вдалося прочитати картинку";
        }
    }

    static boolean ready() {
        if (!tried) reload();
        return imageW > 0 && texture != null;
    }

    static int[] size() {
        float scale = AzureVisuals.config.overlayScale / 100f;
        float fit = Math.min(1f, 220f / imageW);
        return new int[]{Math.max(8, (int) (imageW * fit * scale)), Math.max(8, (int) (imageH * fit * scale))};
    }

    static void draw(DrawContext ctx, int x, int y) {
        int[] size = size();
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ID, x, y, 0f, 0f, size[0], size[1], imageW, imageH, imageW, imageH);
    }
}
