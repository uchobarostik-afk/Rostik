package dev.azure.visuals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Offers a few well-known FPS mods. Nothing is downloaded until a button is pressed. Files come from the
 * Modrinth CDN only and are checked against the SHA-512 hash that Modrinth publishes.
 */
class FpsModsScreen extends PanelScreen {
    private record Mod(String slug, String modId, String title, String about) {
    }

    private static final List<Mod> MODS = List.of(
            new Mod("sodium", "sodium", "Sodium", "Швидший рендер, головний мод для FPS"),
            new Mod("lithium", "lithium", "Lithium", "Оптимізація логіки гри й світу"),
            new Mod("ferrite-core", "ferritecore", "FerriteCore", "Менше використання пам'яті"),
            new Mod("modernfix", "modernfix", "ModernFix", "Швидший запуск і менше лагів"),
            new Mod("entityculling", "entityculling", "Entity Culling", "Не малює мобів за стінами"),
            new Mod("immediatelyfast", "immediatelyfast", "ImmediatelyFast", "Швидший інтерфейс і текст"),
            new Mod("dynamic-fps", "dynamic_fps", "Dynamic FPS", "Менше FPS, коли вікно неактивне"));

    private final boolean[] selected = new boolean[MODS.size()];
    private final String[] status = new String[MODS.size()];
    private volatile boolean working;

    FpsModsScreen(Screen parent) {
        super("Оптимізація FPS", parent);
        for (int i = 0; i < MODS.size(); i++) {
            boolean installed = installed(MODS.get(i));
            selected[i] = !installed;
            status[i] = installed ? "встановлено" : "";
        }
    }

    static boolean anyMissing() {
        for (Mod m : MODS) if (!installed(m)) return true;
        return false;
    }

    private static boolean installed(Mod m) {
        return FabricLoader.getInstance().isModLoaded(m.modId());
    }

    @Override
    void draw(DrawContext ctx, int mx, int my) {
        label(ctx, "Ці моди прибирають лаги. Завантаження з Modrinth", px() + 12, py() + 30, Theme.MUTED);
        label(ctx, "лише після натискання кнопки. Потім перезапусти гру.", px() + 12, py() + 42, Theme.MUTED);
        for (int i = 0; i < MODS.size(); i++) {
            Mod m = MODS.get(i);
            int y = py() + 58 + i * 20;
            boolean isInstalled = installed(m) || "готово".equals(status[i]);
            Theme.round(ctx, px() + 12, y, 276, 18, 5, selected[i] && !isInstalled ? Theme.fade(Theme.accent(), 0.3f) : Theme.CARD);
            label(ctx, (isInstalled ? "§a✔ " : selected[i] ? "§b■ " : "§7□ ") + "§r" + m.title(), px() + 18, y + 5, Theme.TEXT);
            label(ctx, textRenderer.trimToWidth(status[i].isEmpty() ? m.about() : status[i], 140), px() + 120, y + 5, Theme.MUTED);
            int index = i;
            if (!isInstalled && !working) area(px() + 12, y, 276, 18, () -> selected[index] = !selected[index]);
        }
        button(ctx, working ? "Завантаження…" : "Завантажити вибрані", px() + 12, py() + 206 - 4, 140, mx, my, this::start);
        button(ctx, "Не зараз", px() + 158, py() + 206 - 4, 60, mx, my, this::close);
        button(ctx, "Не питати", px() + 224, py() + 206 - 4, 64, mx, my, () -> {
            AzureVisuals.config.fpsPrompt = false;
            close();
        });
    }

    private void start() {
        if (working) return;
        List<Integer> todo = new ArrayList<>();
        for (int i = 0; i < MODS.size(); i++) if (selected[i] && !installed(MODS.get(i))) todo.add(i);
        if (todo.isEmpty()) return;
        working = true;
        Thread thread = new Thread(() -> {
            for (int i : todo) {
                status[i] = "завантаження…";
                try {
                    download(MODS.get(i));
                    status[i] = "готово";
                } catch (Exception e) {
                    status[i] = "немає для цієї версії";
                }
            }
            working = false;
            client.execute(() -> Extras.notify("Моди завантажено. Перезапусти Minecraft"));
        }, "azurevisuals-fpsmods");
        thread.setDaemon(true);
        thread.start();
    }

    private static void download(Mod mod) throws Exception {
        String mc = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                .getMetadata().getVersion().getFriendlyString();
        String query = "?game_versions=" + URLEncoder.encode("[\"" + mc + "\"]", StandardCharsets.UTF_8)
                + "&loaders=" + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8);
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpRequest api = HttpRequest.newBuilder(URI.create("https://api.modrinth.com/v2/project/" + mod.slug() + "/version" + query))
                .header("User-Agent", "azurevisuals/" + Updater.BUILD + " (fps mods prompt)")
                .timeout(Duration.ofSeconds(15)).GET().build();
        String body = http.send(api, HttpResponse.BodyHandlers.ofString()).body();
        JsonArray versions = JsonParser.parseString(body).getAsJsonArray();
        JsonObject chosen = null;
        for (JsonElement e : versions) {
            JsonObject v = e.getAsJsonObject();
            if ("release".equals(v.get("version_type").getAsString())) {
                chosen = v;
                break;
            }
            if (chosen == null) chosen = v;
        }
        if (chosen == null) throw new Exception("no version");
        JsonObject file = null;
        for (JsonElement e : chosen.getAsJsonArray("files")) {
            JsonObject f = e.getAsJsonObject();
            if (file == null || f.get("primary").getAsBoolean()) file = f;
        }
        if (file == null) throw new Exception("no file");
        String url = file.get("url").getAsString();
        String name = file.get("filename").getAsString();
        String hash = file.getAsJsonObject("hashes").get("sha512").getAsString().toLowerCase(Locale.ROOT);
        if (!url.startsWith("https://cdn.modrinth.com/") || !name.endsWith(".jar") || !name.matches("[A-Za-z0-9._+\\-]+")) {
            throw new Exception("bad file");
        }
        Path mods = FabricLoader.getInstance().getGameDir().resolve("mods");
        Files.createDirectories(mods);
        Path temp = mods.resolve(name + ".part");
        HttpRequest get = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "azurevisuals")
                .timeout(Duration.ofSeconds(120)).GET().build();
        HttpResponse<InputStream> response = http.send(get, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) throw new Exception("status");
        MessageDigest digest = MessageDigest.getInstance("SHA-512");
        long total = 0;
        try (InputStream in = response.body(); var out = Files.newOutputStream(temp)) {
            byte[] buffer = new byte[16384];
            int n;
            while ((n = in.read(buffer)) > 0) {
                total += n;
                if (total > 40L * 1024 * 1024) throw new Exception("too big");
                digest.update(buffer, 0, n);
                out.write(buffer, 0, n);
            }
        } catch (Exception e) {
            Files.deleteIfExists(temp);
            throw e;
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format("%02x", b));
        if (!hex.toString().equals(hash)) {
            Files.deleteIfExists(temp);
            throw new Exception("hash");
        }
        Files.move(temp, mods.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }
}
