package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sends a waypoint to friends through /msg and reads the ones received. */
public final class Sharing {
    private static final Pattern FORMAT = Pattern.compile(
            "AVWP:(-?\\d{1,8}):(-?\\d{1,5}):(-?\\d{1,8}):([a-z0-9_./-]{1,40}):([^:]{1,24})");
    static Config.Waypoint pending;
    private static String lastSent = "";
    private static long lastTime;

    static void share(MinecraftClient mc, Config.Waypoint w) {
        if (mc.player == null) return;
        if (System.currentTimeMillis() - lastTime < 5000) {
            Extras.notify("Зачекай кілька секунд");
            return;
        }
        String dimension = w.dimension.substring(w.dimension.indexOf(':') + 1);
        String name = w.name.replace(':', ' ').replace('§', ' ');
        String data = "AVWP:" + w.x + ":" + w.y + ":" + w.z + ":" + dimension + ":" + name;
        int sent = 0;
        for (String friend : AzureVisuals.config.friends) {
            if (sent == 5) break;
            if (!friend.matches("[A-Za-z0-9_]{1,16}") || mc.player.networkHandler.getPlayerListEntry(friend) == null) continue;
            mc.player.networkHandler.sendChatCommand("msg " + friend + " " + data);
            sent++;
        }
        if (sent > 0) {
            lastSent = data;
            lastTime = System.currentTimeMillis();
        }
        Extras.notify(sent > 0 ? "Мітку надіслано друзям: " + sent : "Немає друзів онлайн");
    }

    static void receive(String message) {
        Matcher m = FORMAT.matcher(message);
        if (!m.find()) return;
        // ignore the echo of our own message
        if (System.currentTimeMillis() - lastTime < 5000 && message.contains(lastSent)) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Config.Waypoint w = new Config.Waypoint();
        w.x = Integer.parseInt(m.group(1));
        w.y = Integer.parseInt(m.group(2));
        w.z = Integer.parseInt(m.group(3));
        w.dimension = "minecraft:" + m.group(4);
        w.name = m.group(5).trim();
        w.world = Waypoints.world(mc);
        pending = w;
        Extras.notify("Отримано мітку " + w.name + ". N: прийняти");
    }

    static void accept() {
        if (pending == null) return;
        Waypoints.pin(pending);
        AzureVisuals.config.waypoints.add(pending);
        AzureVisuals.config.save();
        Extras.notify("Мітку прийнято: " + pending.name);
        pending = null;
    }
}
