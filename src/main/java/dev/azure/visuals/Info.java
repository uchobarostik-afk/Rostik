package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Information lines, warnings, stopwatch and the bars under the crosshair. */
final class Info {
    static final List<String> LINES = new ArrayList<>();

    private static long sessionStart, stopwatchStart, stopwatchTotal, lastReminder;
    private static boolean running, wasDead, toolWarned, elytraWarned, fullWarned, hungerWarned;
    private static double distance;
    private static int deaths, totems = -1, ticks;

    static void toggleStopwatch() {
        long now = System.currentTimeMillis();
        if (running) {
            stopwatchTotal = now - stopwatchStart;
            running = false;
            Extras.notify("Секундомір: " + time(stopwatchTotal));
        } else {
            stopwatchStart = now;
            running = true;
            Extras.notify("Секундомір запущено");
        }
    }

    static void copyCoords(MinecraftClient mc) {
        if (mc.player == null) return;
        mc.keyboard.setClipboard(mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ());
        Extras.notify("Координати скопійовано");
    }

    private static String time(long millis) {
        long s = millis / 1000;
        return String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }

    private static boolean low(ItemStack stack) {
        return stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() <= stack.getMaxDamage() / 10;
    }

    static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            sessionStart = 0;
            totems = -1;
            distance = 0;
            deaths = 0;
            return;
        }
        Config c = AzureVisuals.config;
        long now = System.currentTimeMillis();
        if (sessionStart == 0) sessionStart = lastReminder = now;

        double dx = mc.player.getX() - mc.player.lastX;
        double dz = mc.player.getZ() - mc.player.lastZ;
        double step = Math.sqrt(dx * dx + dz * dz);
        if (step < 10) distance += step; // ignore teleports

        boolean dead = mc.player.getHealth() <= 0;
        if (dead && !wasDead) deaths++;
        wasDead = dead;

        if (++ticks % 10 != 0) return;

        int free = 0, totemCount = 0, held = 0;
        ItemStack hand = mc.player.getMainHandStack();
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (i < 36 && stack.isEmpty()) free++;
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) totemCount += stack.getCount();
            if (!hand.isEmpty() && stack.isOf(hand.getItem())) held += stack.getCount();
        }

        // a used totem leaves absorption behind, a moved one is moved inside a screen
        if (c.totemAlert && totems >= 0 && totemCount < totems && mc.currentScreen == null
                && mc.player.getAbsorptionAmount() > 0) {
            Extras.notify("Тотем спрацював! Залишилось: " + totemCount);
        }
        totems = totemCount;

        toolWarned = warn(c.toolWarning && low(hand), toolWarned, "Інструмент майже зламався");
        ItemStack chest = mc.player.getEquippedStack(EquipmentSlot.CHEST);
        elytraWarned = warn(c.elytraWarning && chest.isOf(Items.ELYTRA) && low(chest), elytraWarned, "Елітри майже зламались");
        fullWarned = warn(c.fullWarning && free == 0, fullWarned, "Інвентар повний");
        hungerWarned = warn(c.hungerWarning && mc.player.getHungerManager().getFoodLevel() <= 6, hungerWarned, "Час поїсти");
        if (c.breakReminder && now - lastReminder > 60 * 60 * 1000L) {
            lastReminder = now;
            Extras.notify("Минула година, зроби перерву");
        }

        LINES.clear();
        BlockPos pos = mc.player.getBlockPos();
        if (c.infoBiome) {
            mc.world.getBiome(pos).getKey().ifPresent(key -> LINES.add("Біом: " + Text.translatable(
                    "biome." + key.getValue().getNamespace() + "." + key.getValue().getPath()).getString()));
        }
        if (c.infoLight) LINES.add("Світло від блоків: " + mc.world.getLightLevel(LightType.BLOCK, pos));
        if (c.infoChunk) LINES.add("Чанк " + (pos.getX() >> 4) + " " + (pos.getZ() >> 4)
                + " (в ньому " + (pos.getX() & 15) + " " + (pos.getZ() & 15) + ")");
        if (c.infoDay) {
            long t = mc.world.getTimeOfDay();
            long minutes = (t % 24000 + 6000) % 24000 * 60 / 1000;
            LINES.add("День " + (t / 24000 + 1) + ", " + String.format("%02d:%02d", minutes / 60, minutes % 60));
        }
        if (c.infoNether) {
            if (mc.world.getRegistryKey() == World.NETHER) LINES.add("Верхній світ: " + pos.getX() * 8 + " " + pos.getZ() * 8);
            else if (mc.world.getRegistryKey() == World.OVERWORLD) {
                LINES.add("Незер: " + Math.floorDiv(pos.getX(), 8) + " " + Math.floorDiv(pos.getZ(), 8));
            }
        }
        if (c.infoSaturation) LINES.add(String.format("Їжа %d, насичення %.1f",
                mc.player.getHungerManager().getFoodLevel(), mc.player.getHungerManager().getSaturationLevel()));
        if (c.infoSlots) LINES.add("Вільні слоти: " + free);
        if (c.infoHeld && !hand.isEmpty()) LINES.add("Усього в інвентарі: " + held);
        if (c.infoBlock && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            LINES.add("Блок: " + mc.world.getBlockState(hit.getBlockPos()).getBlock().getName().getString());
        }
        if (c.infoDirection) {
            String[] names = {"Південь", "Захід", "Північ", "Схід"};
            LINES.add("Напрям: " + names[Math.floorMod(Math.round(mc.player.getYaw() / 90f), 4)]);
        }
        if (c.infoDurability && hand.isDamageable()) {
            LINES.add("Міцність: " + (hand.getMaxDamage() - hand.getDamage()) + " / " + hand.getMaxDamage());
        }
        if (c.infoEntities) {
            int near = 0;
            for (net.minecraft.entity.Entity e : mc.world.getEntities()) {
                if (e instanceof net.minecraft.entity.LivingEntity && e != mc.player && e.squaredDistanceTo(mc.player) < 32 * 32) near++;
            }
            LINES.add("Істот поруч: " + near);
        }
        if (c.infoTargetDist && mc.crosshairTarget != null && mc.crosshairTarget.getType() != HitResult.Type.MISS) {
            LINES.add(String.format("До цілі: %.1f м", mc.crosshairTarget.getPos().distanceTo(mc.player.getEyePos())));
        }
        if (c.infoSession) LINES.add("У грі " + time(now - sessionStart));
        if (c.infoDistance) LINES.add("Пройдено " + (int) distance + " м");
        if (c.infoDeaths) LINES.add("Смертей: " + deaths);
        if (c.infoMemory) {
            Runtime r = Runtime.getRuntime();
            LINES.add("Пам'ять " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " МБ");
        }
        if (running) LINES.add("Секундомір " + time(now - stopwatchStart));
    }

    private static boolean warn(boolean active, boolean already, String text) {
        if (active && !already) Extras.notify(text);
        return active;
    }

    static void bars(DrawContext ctx, MinecraftClient mc) {
        if (!mc.options.getPerspective().isFirstPerson()) return;
        Config c = AzureVisuals.config;
        int x = ctx.getScaledWindowWidth() / 2 - 8;
        int y = ctx.getScaledWindowHeight() / 2 + 10;
        float attack = mc.player.getAttackCooldownProgress(0f);
        if (c.attackBar && attack < 1f) {
            ctx.fill(x, y, x + 17, y + 2, 0x90000000);
            ctx.fill(x, y, x + (int) (17 * attack), y + 2, Theme.accent());
        }
        float cooldown = mc.player.getItemCooldownManager().getCooldownProgress(mc.player.getMainHandStack(), 0f);
        if (c.cooldownBar && cooldown > 0f) {
            ctx.fill(x, y + 4, x + 17, y + 6, 0x90000000);
            ctx.fill(x, y + 4, x + (int) (17 * cooldown), y + 6, 0xFFFFD84A);
        }
    }
}
