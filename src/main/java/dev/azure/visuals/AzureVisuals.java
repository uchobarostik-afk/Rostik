package dev.azure.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

public class AzureVisuals implements ClientModInitializer {
    public static Config config;

    private final Set<Integer> heldKeys = new HashSet<>();
    private int commandCooldown;

    @Override
    public void onInitializeClient() {
        config = Config.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("azurevisuals", "main"));
        KeyBinding menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        KeyBinding waypointKey = key("waypoint", GLFW.GLFW_KEY_B, category);
        KeyBinding friendKey = key("friend", GLFW.GLFW_KEY_G, category);
        KeyBinding zoomKey = key("zoom", GLFW.GLFW_KEY_C, category);
        KeyBinding acceptKey = key("accept", GLFW.GLFW_KEY_N, category);
        KeyBinding stopwatchKey = key("stopwatch", GLFW.GLFW_KEY_K, category);
        KeyBinding copyKey = key("copy", GLFW.GLFW_KEY_J, category);
        KeyBinding hideKey = key("hide", GLFW.GLFW_KEY_O, category);
        KeyBinding chatKey = key("chatlog", GLFW.GLFW_KEY_Y, category);
        KeyBinding quickKey = key("quick", GLFW.GLFW_KEY_RIGHT_CONTROL, category);
        Tweaks.registerInventoryAnimation();
        RecipeHints.register();
        Capes.refresh();
        Updater.check();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new MenuScreen());
            while (waypointKey.wasPressed()) {
                if (client.player != null) {
                    Waypoints.add(client, "", client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ());
                }
            }
            while (friendKey.wasPressed()) Waypoints.toggleFriend(client);
            runBinds(client);
            while (acceptKey.wasPressed()) Sharing.accept();
            Minimap.tick(client);
            while (stopwatchKey.wasPressed()) Info.toggleStopwatch();
            while (copyKey.wasPressed()) Info.copyCoords(client);
            while (hideKey.wasPressed()) Hud.hidden = !Hud.hidden;
            while (chatKey.wasPressed()) client.setScreen(new ChatLogScreen());
            while (quickKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new QuickScreen());
            }
            More.tick(client);
            DamageNumbers.tick();
            Tweaks.tick(client);
            Info.tick(client);
            Navigation.tick(client);
            Extras.zooming = config.zoom && client.currentScreen == null && zoomKey.isPressed();
            Extras.tick(client);
            Effects.tick(client);
            Hud.tick(client);
            Features.tick(client);
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                Sharing.receive(message.getString());
                ChatLog.add(message.getString());
                EventCoords.parse(message.getString());
            }
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) ->
{
                    Sharing.receive(message.getString());
                    ChatLog.add(message.getString());
                });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && entity instanceof LivingEntity living && !living.isInvisible()) {
                Hud.setTarget(living);
                DamageNumbers.track(living);
                Extras.hit();
                More.attacked(living);
                if (config.hitParticles) HitParticles.spawn(living);
            }
            return ActionResult.PASS;
        });

        HudElementRegistry.addLast(Identifier.of("azurevisuals", "hud"),
                (context, tickCounter) -> Hud.render(context));

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (context, tickCounter) -> {
            if (config.crosshair) Hud.crosshair(context);
            else original.render(context, tickCounter);
        });
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.azurevisuals." + name, InputUtil.Type.KEYSYM, code, category));
    }

    private void runBinds(MinecraftClient mc) {
        if (commandCooldown > 0) commandCooldown--;
        if (mc.player == null) return;
        for (Config.Bind bind : config.binds) {
            boolean down = InputUtil.isKeyPressed(mc.getWindow(), bind.key);
            if (!down) {
                heldKeys.remove(bind.key);
                continue;
            }
            // one press sends one command
            if (!heldKeys.add(bind.key)) continue;
            if (!config.bindsEnabled || mc.currentScreen != null || commandCooldown > 0) continue;
            if (bind.command.startsWith("/")) mc.player.networkHandler.sendChatCommand(bind.command.substring(1));
            else mc.player.networkHandler.sendChatMessage(bind.command);
            commandCooldown = 20;
        }
    }
}
