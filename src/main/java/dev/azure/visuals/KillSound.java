package dev.azure.visuals;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.File;

/** Sound played when a target that you hit dies. Either a game sound or your own kill.wav file. */
final class KillSound {
    static final String[] NAMES = {"Вимкнено", "Тік", "Дзвіночок", "Досвід", "Рівень", "Крит", "Свій файл (kill.wav)"};

    static File file() {
        return FabricLoader.getInstance().getConfigDir().resolve("azurevisuals").resolve("kill.wav").toFile();
    }

    static void play(MinecraftClient mc) {
        Config c = AzureVisuals.config;
        int mode = Math.floorMod(c.killSound, NAMES.length);
        if (mode == 0 || mc.player == null) return;
        float volume = Math.max(0f, Math.min(1f, c.killVolume / 100f));
        if (mode == NAMES.length - 1) {
            custom(volume);
            return;
        }
        SoundEvent sound = switch (mode) {
            case 1 -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
            case 2 -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case 3 -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case 4 -> SoundEvents.ENTITY_PLAYER_LEVELUP;
            default -> SoundEvents.ENTITY_PLAYER_ATTACK_CRIT;
        };
        mc.player.playSound(sound, volume, 1f);
    }

    private static void custom(float volume) {
        File file = file();
        if (!file.isFile()) {
            Extras.notify("Поклади kill.wav у config/azurevisuals");
            return;
        }
        Thread thread = new Thread(() -> {
            try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
                Clip clip = AudioSystem.getClip();
                clip.open(in);
                if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                    float db = (float) (20.0 * Math.log10(Math.max(0.0001f, volume)));
                    gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
                }
                clip.addLineListener(event -> {
                    if (event.getType() == javax.sound.sampled.LineEvent.Type.STOP) clip.close();
                });
                clip.start();
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> Extras.notify("kill.wav має бути у форматі WAV"));
            }
        }, "azurevisuals-killsound");
        thread.setDaemon(true);
        thread.start();
    }
}
