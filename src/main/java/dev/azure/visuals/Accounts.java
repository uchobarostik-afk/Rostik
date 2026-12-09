package dev.azure.visuals;

import dev.azure.visuals.mixin.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/**
 * Changes the player name for the next connection without restarting. This is an offline
 * name, so it only works in singleplayer and on servers with online-mode turned off.
 */
public final class Accounts {
    private static Session original;

    static boolean valid(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{3,16}");
    }

    static String current() {
        return MinecraftClient.getInstance().getSession().getUsername();
    }

    static boolean change(String name) {
        if (!valid(name)) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (original == null) original = mc.getSession();
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        ((MinecraftClientAccessor) mc).azurevisuals$setSession(
                new Session(name, uuid, "0", Optional.empty(), Optional.empty()));
        Config c = AzureVisuals.config;
        c.nicks.removeIf(n -> n.equalsIgnoreCase(name));
        c.nicks.add(0, name);
        while (c.nicks.size() > 8) c.nicks.remove(c.nicks.size() - 1);
        c.save();
        return true;
    }

    static boolean restore() {
        if (original == null) return false;
        ((MinecraftClientAccessor) MinecraftClient.getInstance()).azurevisuals$setSession(original);
        original = null;
        return true;
    }

    static boolean changed() {
        return original != null;
    }

    static String random() {
        String[] a = {"Blue", "Swift", "Quiet", "Brave", "Lucky", "Frost", "Neon", "Pixel", "Wild", "Calm"};
        String[] b = {"Fox", "Wolf", "Owl", "Cat", "Bear", "Hawk", "Lynx", "Moth", "Crow", "Deer"};
        return a[(int) (Math.random() * a.length)] + b[(int) (Math.random() * b.length)] + (int) (Math.random() * 100);
    }
}
