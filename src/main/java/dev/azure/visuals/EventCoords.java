package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Server announcements with coordinates become a navigation waypoint, in the chosen world. */
final class EventCoords {
    static final String[] WORLDS = {"Верхній світ", "Незер", "Енд", "Поточний світ"};
    private static final String[] IDS = {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"};
    private static final String[] WORDS = {"івент", "ивент", "event", "коорд", "coord", "cord", "/tp"};
    private static final Pattern LABELED = Pattern.compile(
            "[xXхХ]\\s*[:=]?\\s*(-?\\d{1,8})(?:[\\s,;/]+[yYуУ]\\s*[:=]?\\s*(-?\\d{1,4}))?[\\s,;/]+[zZзЗ]\\s*[:=]?\\s*(-?\\d{1,8})");
    private static final Pattern PLAIN = Pattern.compile(
            "(?<![\\w.:-])(-?\\d{1,8})[\\s,;/]+(-?\\d{1,4})[\\s,;/]+(-?\\d{1,8})(?![\\w.])");
    private static long last;
    private static String lastKey = "";

    static void parse(String message) {
        Config c = AzureVisuals.config;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.eventCoords || mc.world == null || mc.player == null || message == null) return;
        String lower = message.toLowerCase();
        boolean keyword = false;
        for (String word : WORDS) keyword |= lower.contains(word);
        if (!keyword) return;
        long x, y = 64, z;
        Matcher m = LABELED.matcher(message);
        if (m.find()) {
            x = Long.parseLong(m.group(1));
            z = Long.parseLong(m.group(3));
            if (m.group(2) != null) y = Long.parseLong(m.group(2));
        } else {
            m = PLAIN.matcher(message);
            if (!m.find()) return;
            x = Long.parseLong(m.group(1));
            y = Long.parseLong(m.group(2));
            z = Long.parseLong(m.group(3));
        }
        if (Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000 || y < -128 || y > 1024) return;
        String key = x + " " + y + " " + z;
        long now = System.currentTimeMillis();
        if (key.equals(lastKey) && now - last < 60_000 || now - last < 2000) return;
        last = now;
        lastKey = key;

        Config.Waypoint w = new Config.Waypoint();
        w.name = "Івент";
        w.world = Waypoints.world(mc);
        w.dimension = c.eventDim >= 0 && c.eventDim < IDS.length ? IDS[c.eventDim] : Waypoints.dimension(mc);
        w.x = (int) x;
        w.y = (int) y;
        w.z = (int) z;
        c.waypoints.removeIf(old -> "Івент".equals(old.name) && w.world.equals(old.world));
        w.category = 6;
        Waypoints.pin(w);
        c.waypoints.add(w);
        c.save();
        Extras.notify("Івент: " + key + ", мітка поставлена");
    }
}
