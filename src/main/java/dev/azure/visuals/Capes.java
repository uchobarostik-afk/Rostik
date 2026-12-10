package dev.azure.visuals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Own cape from config/azurevisuals/cape.png, plus capes of other players with this mod. The
 * list of capes is a small JSON file {"nick": "https://.../cape.png"} at the address from the menu.
 */
public final class Capes {
    private static final Map<String, Identifier> TEXTURES = new ConcurrentHashMap<>();
    private static final Map<String, byte[]> PENDING = new ConcurrentHashMap<>();
    private static final int LIMIT = 256 * 1024;
    /** Capes that are built into the mod. Players can be mapped to them by name in capes.json. */
    public static final String[] LIBRARY = {"azure", "midnight", "sunset", "aurora", "forest", "ember",
            "sakura", "ocean", "royal", "mono", "neon", "gold"};
    public static final String[] LIBRARY_NAMES = {"Азур", "Північ", "Захід сонця", "Північне сяйво", "Ліс", "Жар",
            "Сакура", "Океан", "Королівський", "Моно", "Неон", "Золото"};
    private static final Map<String, String> CHOICES = new ConcurrentHashMap<>();

    public static Identifier library(String name) {
        for (String s : LIBRARY) if (s.equals(name)) return Identifier.of("azurevisuals", "textures/capes/lib/" + s + ".png");
        return null;
    }

    /** Names listed in the capes.json that is packed into the mod. */
    private static void loadBundled() {
        try (InputStream in = Capes.class.getResourceAsStream("/assets/azurevisuals/capes.json")) {
            if (in == null) return;
            JsonElement root = JsonParser.parseString(new String(in.readAllBytes()));
            if (!root.isJsonObject()) return;
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
                if (e.getValue().isJsonPrimitive() && library(e.getValue().getAsString()) != null) {
                    CHOICES.put(key(e.getKey()), e.getValue().getAsString());
                }
            }
        } catch (Exception ignored) {
        }
    }

    static Path ownFile() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("azurevisuals").resolve("cape.png");
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
    }

    /** Called from the render thread for every player. */
    public static Identifier textureFor(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!PENDING.isEmpty() && mc.isOnThread()) {
            for (String k : PENDING.keySet().toArray(new String[0])) {
                byte[] data = PENDING.remove(k);
                if (data != null) load(mc, k, data);
            }
        }
        if (name.equalsIgnoreCase(Accounts.current())) {
            String own = AzureVisuals.config == null ? "" : AzureVisuals.config.capeChoice;
            Identifier lib = library(own);
            if (lib != null) return lib;
            if (TEXTURES.containsKey("self")) return TEXTURES.get("self");
        }
        String chosen = CHOICES.get(key(name));
        if (chosen != null) return library(chosen);
        return TEXTURES.get(key(name));
    }

    private static void load(MinecraftClient mc, String k, byte[] data) {
        try (InputStream in = new ByteArrayInputStream(data)) {
            NativeImage image = NativeImage.read(in);
            int w = image.getWidth();
            int h = image.getHeight();
            if (w < 8 || h < 8 || w > 512 || h > 512) {
                image.close();
                return;
            }
            NativeImageBackedTexture texture = new NativeImageBackedTexture("azurevisuals_cape_" + k, w, h, true);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) texture.getImage().setColorArgb(x, y, image.getColorArgb(x, y));
            }
            image.close();
            texture.upload();
            Identifier id = Identifier.of("azurevisuals", "textures/capes/" + k + ".png");
            mc.getTextureManager().registerTexture(id, texture);
            TEXTURES.put(k, id);
        } catch (Exception ignored) {
        }
    }

    /** Reads the own cape file and downloads the list of other capes. Never blocks the game. */
    public static final String DEFAULT_URL = "https://raw.githubusercontent.com/uchobarostik-afk/Rostik/main/capes.json";

    public static void refresh() {
        Thread thread = new Thread(() -> {
            loadBundled();
            try {
                Path own = ownFile();
                if (Files.exists(own) && Files.size(own) <= LIMIT) PENDING.put("self", Files.readAllBytes(own));
            } catch (Exception ignored) {
            }
            String url = AzureVisuals.config == null ? "" : AzureVisuals.config.capesUrl;
            if (url == null || url.isBlank()) url = DEFAULT_URL;
            if (!url.startsWith("https://")) return;
            try {
                HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
                JsonElement root = JsonParser.parseString(new String(fetch(http, url, 64 * 1024)));
                if (!root.isJsonObject()) return;
                JsonObject list = root.getAsJsonObject();
                int count = 0;
                for (Map.Entry<String, JsonElement> e : list.entrySet()) {
                    if (count++ >= 40) break;
                    String link = e.getValue().isJsonPrimitive() ? e.getValue().getAsString() : "";
                    if (library(link) != null) {
                        CHOICES.put(key(e.getKey()), link);
                        continue;
                    }
                    if (!link.startsWith("https://")) continue;
                    try {
                        PENDING.put(key(e.getKey()), fetch(http, link, LIMIT));
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ignored) {
            }
        }, "azurevisuals-capes");
        thread.setDaemon(true);
        thread.start();
    }

    private static byte[] fetch(HttpClient http, String url, int limit) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) throw new Exception("status");
            byte[] data = in.readNBytes(limit + 1);
            if (data.length > limit) throw new Exception("too big");
            return data;
        }
    }
}
