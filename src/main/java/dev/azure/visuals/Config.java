package dev.azure.visuals;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public boolean watermark = true;
    public boolean info = true;
    public boolean armor = true;
    public boolean effects = true;
    public boolean targetHud = true;
    public boolean hitParticles = true;
    public boolean trail = true;
    public boolean jumpCircle = true;
    public boolean chinaHat = true;
    public boolean crosshair = true;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("azurevisuals.json");

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            System.err.println("[AzureVisuals] config load failed: " + e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(FILE, new Gson().toJson(this));
        } catch (Exception e) {
            System.err.println("[AzureVisuals] config save failed: " + e);
        }
    }
}
