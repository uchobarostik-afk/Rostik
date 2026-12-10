package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

public final class Waypoints {
    static final String[] CAT_NAMES = {"Загальне", "Дім", "Шахта", "Ферма", "Портал", "Небезпека", "Івент"};
    static final int[] CAT_COLORS = {0x38BDF8, 0x4ADE80, 0x9CA3AF, 0xFACC15, 0xC084FC, 0xEF4444, 0xFB923C};
    static final String[] CAT_CODES = {"§b", "§a", "§7", "§e", "§d", "§c", "§6"};

    static int cat(Config.Waypoint w) {
        return Math.floorMod(w.category, CAT_NAMES.length);
    }

    static String world(MinecraftClient mc) {
        if (mc.getCurrentServerEntry() != null) return mc.getCurrentServerEntry().address;
        if (mc.isInSingleplayer() && mc.getServer() != null) return mc.getServer().getSaveProperties().getLevelName();
        return "unknown";
    }

    static String dimension(MinecraftClient mc) {
        return mc.world.getRegistryKey().getValue().toString();
    }

    static List<Config.Waypoint> here(MinecraftClient mc) {
        List<Config.Waypoint> list = new ArrayList<>();
        if (mc.world == null) return list;
        String w = world(mc);
        String d = dimension(mc);
        for (Config.Waypoint p : AzureVisuals.config.waypoints) {
            if (w.equals(p.world) && d.equals(p.dimension)) list.add(p);
        }
        return list;
    }

    static void add(MinecraftClient mc, String name, int x, int y, int z) {
        if (mc.world == null) return;
        Config.Waypoint p = new Config.Waypoint();
        p.name = name.isBlank() ? "Мітка " + (here(mc).size() + 1) : name.trim();
        p.world = world(mc);
        p.dimension = dimension(mc);
        p.x = x;
        p.y = y;
        p.z = z;
        pin(p);
        AzureVisuals.config.waypoints.add(p);
        AzureVisuals.config.save();
        message(mc, "Мітку додано: " + p.name + " (" + x + " " + y + " " + z + ")");
    }

    /** Only one waypoint is the navigation target at a time. */
    static void pin(Config.Waypoint target) {
        for (Config.Waypoint w : AzureVisuals.config.waypoints) w.pinned = false;
        target.pinned = true;
    }

    static Config.Waypoint pinned(MinecraftClient mc) {
        for (Config.Waypoint w : here(mc)) {
            if (w.pinned) return w;
        }
        return null;
    }

    static void toggleFriend(MinecraftClient mc) {
        if (!(mc.targetedEntity instanceof PlayerEntity other) || other.isInvisible()) {
            message(mc, "Наведи приціл на гравця");
            return;
        }
        String name = other.getName().getString();
        Config c = AzureVisuals.config;
        if (c.isFriend(name)) {
            c.friends.removeIf(f -> f.equalsIgnoreCase(name));
            message(mc, name + " видалений з друзів");
        } else {
            c.friends.add(name);
            message(mc, name + " доданий у друзі");
        }
        c.save();
    }

    static void message(MinecraftClient mc, String text) {
        Extras.notify(text);
    }
}
