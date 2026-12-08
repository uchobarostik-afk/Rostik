package dev.azure.visuals;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

import java.util.Map;
import java.util.WeakHashMap;

/** Client-only world look, smooth animations and auto sprint. */
public final class Tweaks {
    static final String[] TIMES = {"Як на сервері", "Світанок", "День", "Захід сонця", "Ніч"};
    private static final long[] TIME_VALUES = {0, 0, 6000, 12500, 18000};
    static final String[] WEATHER = {"Як на сервері", "Ясно", "Дощ / сніг", "Гроза"};

    private static boolean weatherChanged, sprinting;
    private static float oldRain, oldThunder;
    private static float slot = -1;
    private static long slotTime = System.nanoTime();
    private static final Map<Screen, Long> OPENED = new WeakHashMap<>();

    static void tick(MinecraftClient mc) {
        Config c = AzureVisuals.config;
        if (mc.world == null || mc.player == null) {
            weatherChanged = false;
            return;
        }
        int time = Math.floorMod(c.timeMode, TIMES.length);
        if (time != 0) mc.world.setTime(mc.world.getTime(), TIME_VALUES[time], false);

        int weather = Math.floorMod(c.weatherMode, WEATHER.length);
        if (weather != 0) {
            if (!weatherChanged) {
                oldRain = mc.world.getRainGradient(1f);
                oldThunder = mc.world.getThunderGradient(1f);
                weatherChanged = true;
            }
            mc.world.setRainGradient(weather >= 2 ? 1f : 0f);
            mc.world.setThunderGradient(weather == 3 ? 1f : 0f);
        } else if (weatherChanged) {
            mc.world.setRainGradient(oldRain);
            mc.world.setThunderGradient(oldThunder);
            weatherChanged = false;
        }

        // same effect as holding the sprint key while walking forward
        boolean sprint = c.autoSprint && mc.currentScreen == null && mc.options.forwardKey.isPressed();
        if (sprint) {
            mc.options.sprintKey.setPressed(true);
            sprinting = true;
        } else if (sprinting) {
            mc.options.sprintKey.setPressed(false);
            sprinting = false;
        }
    }

    /** Pixels to move the hotbar selection frame from its real position. */
    public static int hotbarOffset() {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - slotTime) / 1_000_000_000f);
        slotTime = now;
        if (mc.player == null) return 0;
        int selected = mc.player.getInventory().getSelectedSlot();
        if (slot < 0 || !AzureVisuals.config.smoothHotbar) slot = selected;
        slot += (selected - slot) * Math.min(1f, dt * 18f);
        return Math.round((slot - selected) * 20f);
    }

    static void registerInventoryAnimation() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?>)) return;
            OPENED.putIfAbsent(screen, System.nanoTime());
            boolean[] pushed = {false};
            ScreenEvents.beforeRender(screen).register((s, ctx, mouseX, mouseY, delta) -> {
                float t = (System.nanoTime() - OPENED.getOrDefault(s, 0L)) / 220_000_000f;
                pushed[0] = AzureVisuals.config.smoothInventory && t < 1f;
                if (!pushed[0]) return;
                float ease = Theme.ease(t);
                float scale = 0.9f + 0.1f * ease;
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(s.width / 2f, s.height / 2f + (1f - ease) * 24f);
                ctx.getMatrices().scale(scale, scale);
                ctx.getMatrices().translate(-s.width / 2f, -s.height / 2f);
            });
            ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, delta) -> {
                if (pushed[0]) ctx.getMatrices().popMatrix();
                pushed[0] = false;
            });
        });
    }
}
