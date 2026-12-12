package dev.azure.visuals;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Keeps the last few copies of the settings file; one is made when a new build starts. */
final class Backup {
    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("azurevisuals").resolve("backups");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("azurevisuals2.json");
    }

    /** Called once at start before the settings are changed. */
    static void run() {
        try {
            Config c = AzureVisuals.config;
            if (c == null || !Files.exists(file())) return;
            boolean newBuild = c.lastBuild != Updater.BUILD;
            Files.createDirectories(dir());
            Path target = dir().resolve("build" + c.lastBuild + "-" + (System.currentTimeMillis() / 1000) + ".json");
            if (newBuild || Files.list(dir()).findAny().isEmpty()) Files.copy(file(), target, StandardCopyOption.REPLACE_EXISTING);
            c.lastBuild = Updater.BUILD;
            c.save();
            try (Stream<Path> files = Files.list(dir())) {
                List<Path> old = files.sorted(Comparator.comparingLong(Backup::modified).reversed()).skip(5).toList();
                for (Path p : old) Files.deleteIfExists(p);
            }
        } catch (IOException ignored) {
        }
    }

    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    /** Copy of the current settings, made before a full reset so "restore from copy" can bring them back. */
    static void snapshot() {
        try {
            Config c = AzureVisuals.config;
            if (c == null) return;
            c.save();
            Files.createDirectories(dir());
            Files.copy(file(), dir().resolve("before-reset-" + (System.currentTimeMillis() / 1000) + ".json"),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
        }
    }

    static void restore(MinecraftClient mc) {
        try (Stream<Path> files = Files.list(dir())) {
            Path latest = files.max(Comparator.comparingLong(Backup::modified)).orElse(null);
            if (latest == null) {
                Extras.notify("Копій ще немає");
                return;
            }
            Config loaded = new com.google.gson.Gson().fromJson(Files.readString(latest), Config.class);
            if (loaded == null) return;
            Config c = AzureVisuals.config;
            for (java.lang.reflect.Field f : Config.class.getFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || java.lang.reflect.Modifier.isFinal(f.getModifiers())) continue;
                f.set(c, f.get(loaded));
            }
            c.lastBuild = Updater.BUILD;
            c.save();
            Extras.notify("Налаштування відновлено з копії");
        } catch (Exception e) {
            Extras.notify("Не вдалося відновити");
        }
    }
}
