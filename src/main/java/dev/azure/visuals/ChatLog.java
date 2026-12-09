package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

final class ChatLog {
    static final List<String> LINES = new ArrayList<>();
    private static long lastMention;

    static void add(String message) {
        if (message == null || message.isBlank() || message.startsWith("AVWP:") || message.contains("AVWP:")) return;
        LINES.add(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + "  " + message);
        if (LINES.size() > 400) LINES.remove(0);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (AzureVisuals.config.mentionAlert && mc.player != null) {
            String me = mc.player.getName().getString();
            long now = System.currentTimeMillis();
            boolean own = message.startsWith("<" + me + ">") || message.startsWith(me + ":");
            if (!own && message.toLowerCase().contains(me.toLowerCase()) && now - lastMention > 3000) {
                lastMention = now;
                Extras.notify("Тебе згадали в чаті");
            }
        }
    }
}
