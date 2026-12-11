package dev.azure.visuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"HUD", "Візуали", "Мітки", "Друзі", "Бінди", "Стиль", "Профілі", "Удар", "Світ", "Інфо", "Ще", "Інше", "Плюс", "Утиліти", "Вигляд"};
    private static final int W = 316, H = 280, SIDE = 70, PER_PAGE = 5;
    private static int tab = 0;
    private static final int SLIDER_OFFSET = 14, SLIDER_WIDTH = 180;

    private final int[] sliderY = new int[3];
    private int draggingSlider = -1;

    private record Zone(int x, int y, int w, int h, Runnable action) {
    }

    private final List<Zone> zones = new ArrayList<>();
    private final List<TextFieldWidget> fields = new ArrayList<>();
    private TextFieldWidget searchField;
    private static String searchText = "";
    private final Map<String, Float> knobs = new HashMap<>();

    private float open = 0f;
    private float slide = 0f;
    private boolean closing = false;
    private long last = System.nanoTime();
    private int scroll = 0;
    private boolean waitingKey = false;
    private String pendingCommand = "";

    public MenuScreen() {
        super(Text.literal("Azure Visuals"));
    }

/** How much the whole menu is enlarged. Auto fills as much of the screen as fits. */
    private float uiScale() {
        int percent = AzureVisuals.config.menuScale;
        float fit = Math.min(width / (W + 16f), height / (H + 16f));
        float want = percent <= 0 ? 2.2f : percent / 100f;
        return Math.max(0.6f, Math.min(want, fit));
    }

    private int left() {
        return (int) ((width / uiScale() - W) / 2);
    }

    private int top() {
        return (int) ((height / uiScale() - H) / 2);
    }

    @Override
    protected void init() {
        fields.clear();
        int x = left() + SIDE + 8;
        int y = top() + 30;
        if (tab == 2) {
            field(x, y, 90, "Назва", 24);
            field(x + 94, y, 94, "x y z (або пусто)", 40);
        } else if (tab == 3) {
            field(x, y, 188, "Нік друга", 16);
        } else if (tab == 4) {
            field(x, y, 188, "/команда", 200);
        } else if (tab == 8) {
            field(x, y, 140, "год:хв, напр. 18:30", 5);
        } else if (tab == 12) {
            field(x, y + 158, 140, "https://… посилання на JSON", 300);
        } else if (tab == 11) {
            field(x, y + 138, 226, "Адреса capes.json (https)", 300);
            fields.get(0).setText(AzureVisuals.config.capesUrl);
        }
        makeSearch();
    }

    private void makeSearch() {
        searchField = new TextFieldWidget(textRenderer, Math.round((left() + W - 124) * uiScale()),
                Math.round((top() + 7) * uiScale()), Math.round(112 * uiScale()), Math.round(16 * uiScale()), Text.literal("Пошук"));
        searchField.setMaxLength(24);
        searchField.setPlaceholder(Text.literal("§8Пошук функцій"));
        searchField.setText(searchText);
        searchField.setChangedListener(t -> searchText = t);
        searchField.visible = false;
        addDrawableChild(searchField);
    }

    private static boolean flag(String name) {
        try {
            return Config.class.getField(name).getBoolean(AzureVisuals.config);
        } catch (Exception e) {
            return false;
        }
    }

    private static void flip(String name) {
        try {
            java.lang.reflect.Field f = Config.class.getField(name);
            f.setBoolean(AzureVisuals.config, !f.getBoolean(AzureVisuals.config));
        } catch (Exception ignored) {
        }
    }

    private void searchResults(DrawContext ctx, int cx, int y, float a, float dt) {
        String q = searchText.trim().toLowerCase();
        int shown = 0;
        for (String[] item : SearchIndex.ITEMS) {
            if (!item[0].toLowerCase().contains(q)) continue;
            if (shown >= 20) break;
            String field = item[1];
            toggleAt(ctx, item[0], () -> flag(field), () -> flip(field), cx + (shown % 2) * 116, y + 28 + (shown / 2) * 22, a, dt);
            shown++;
        }
        if (shown == 0) text(ctx, "Нічого не знайдено", cx, y + 34, Theme.MUTED, a);
        else text(ctx, "Знайдено: " + shown, cx, y + 28 + ((shown + 1) / 2) * 22 + 4, Theme.MUTED, a);
    }

    private void field(int x, int y, int w, String hint, int max) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, Math.round(x * uiScale()), Math.round(y * uiScale()),
                Math.round(w * uiScale()), Math.round(18 * uiScale()), Text.literal(hint));
        f.setMaxLength(max);
        f.setPlaceholder(Text.literal("§8" + hint));
        f.visible = false;
        fields.add(f);
        addDrawableChild(f);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(DrawContext ctx, int rawX, int rawY, float delta) {
        float ui = uiScale();
        int mouseX = (int) (rawX / ui);
        int mouseY = (int) (rawY / ui);
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1_000_000_000f);
        last = now;
        open = closing ? Math.max(0f, open - dt * 5f) : Math.min(1f, open + dt * 4f);
        slide = Math.min(1f, slide + dt * 5f);
        if (closing && open <= 0f) {
            AzureVisuals.config.save();
            client.setScreen(null);
            return;
        }
        float ease = 1f - (float) Math.pow(1f - open, 3);
        float slideEase = 1f - (float) Math.pow(1f - slide, 3);
        boolean ready = open >= 1f && !closing;
        boolean searching = !searchText.isBlank();
        for (TextFieldWidget f : fields) f.visible = ready && !searching;
        if (searchField != null) searchField.visible = ready;

        ctx.fill(0, 0, width, height, Theme.fade(0x90000000, ease));
        zones.clear();

        int style = AzureVisuals.config.menuAnim;
        float scale = style == 2 ? 0.5f + 0.5f * ease : style == 3 ? 1f : 0.85f + 0.15f * ease;
        float offsetX = style == 1 ? (1f - ease) * -90f : 0f;
        float offsetY = style == 0 ? (1f - ease) * 20f : 0f;
        float lw = width / ui;
        float lh = height / ui;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(ui, ui);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(lw / 2f + offsetX, lh / 2f + offsetY);
        ctx.getMatrices().scale(scale, scale);
        ctx.getMatrices().translate(-lw / 2f, -lh / 2f);

        int x = left();
        int y = top();
        Theme.shadow(ctx, x, y, W, H, ease);
        Theme.round(ctx, x, y, W, H, 8, Theme.fade(Theme.menuBg(), ease));
        Theme.round(ctx, x + 3, y + 3, SIDE - 3, H - 6, 6, Theme.fade(Theme.CARD, ease));
        ctx.fillGradient(x + SIDE, y + 3, x + W - 6, y + 28, Theme.fade(Theme.accent(), 0.22f * ease), 0);
        text(ctx, "§lAzure", x + 10, y + 10, Theme.accent(), ease);

        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 24 + i * 17;
            int index = i;
            boolean hover = inside(mouseX, mouseY, x + 4, ty, SIDE - 8, 16);
            float glow = animate("tab" + i, i == tab ? 1f : hover ? 0.4f : 0f, dt);
            if (glow > 0.02f) Theme.round(ctx, x + 6, ty, SIDE - 9, 16, 4, Theme.fade(Theme.accent(), 0.3f * glow * ease));
            text(ctx, TABS[i], x + 10, ty + 4, i == tab ? Theme.TEXT : Theme.MUTED, ease);
            zones.add(new Zone(x + 4, ty, SIDE - 8, 16, () -> switchTab(index)));
        }

        int cx = x + SIDE + 8 + (int) ((1f - slideEase) * 14);
        int cy = y + 10;
        float a = ease * Math.max(0.05f, slideEase);
        text(ctx, TABS[tab], cx, cy, Theme.TEXT, a);

        Config c = AzureVisuals.config;
        if (searching) {
            searchResults(ctx, cx, y, a, dt);
        } else switch (tab) {
            case 0 -> {
                int i = 0;
                toggle(ctx, i++, "Watermark", () -> c.watermark, () -> c.watermark = !c.watermark, cx, a, dt);
                toggle(ctx, i++, "FPS і пінг", () -> c.fps, () -> c.fps = !c.fps, cx, a, dt);
                toggle(ctx, i++, "Координати", () -> c.coords, () -> c.coords = !c.coords, cx, a, dt);
                toggle(ctx, i++, "Ефекти", () -> c.effects, () -> c.effects = !c.effects, cx, a, dt);
                toggle(ctx, i++, "Броня", () -> c.armor, () -> c.armor = !c.armor, cx, a, dt);
                toggle(ctx, i++, "Target HUD", () -> c.targetHud, () -> c.targetHud = !c.targetHud, cx, a, dt);
                toggle(ctx, i++, "Клавіші", () -> c.keystrokes, () -> c.keystrokes = !c.keystrokes, cx, a, dt);
                toggle(ctx, i++, "Годинник", () -> c.clock, () -> c.clock = !c.clock, cx, a, dt);
                toggle(ctx, i++, "Швидкість", () -> c.speed, () -> c.speed = !c.speed, cx, a, dt);
                toggle(ctx, i++, "Мало HP", () -> c.lowHpWarning, () -> c.lowHpWarning = !c.lowHpWarning, cx, a, dt);
                toggle(ctx, i++, "Знос броні", () -> c.armorWarning, () -> c.armorWarning = !c.armorWarning, cx, a, dt);
                toggle(ctx, i++, "Сповіщення", () -> c.notifications, () -> c.notifications = !c.notifications, cx, a, dt);
                toggle(ctx, i++, "Предмети", () -> c.itemCounter, () -> c.itemCounter = !c.itemCounter, cx, a, dt);
                toggle(ctx, i++, "CPS і комбо", () -> c.combat, () -> c.combat = !c.combat, cx, a, dt);
                toggle(ctx, i++, "Анімації", () -> c.animations, () -> c.animations = !c.animations, cx, a, dt);
                button(ctx, "Перемістити HUD", cx, y + H - 26, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new HudEditorScreen()));
            }
            case 1 -> {
                int i = 0;
                toggle(ctx, i++, "Удар", () -> c.hitParticles, () -> c.hitParticles = !c.hitParticles, cx, a, dt);
                toggle(ctx, i++, "Слід", () -> c.trail, () -> c.trail = !c.trail, cx, a, dt);
                toggle(ctx, i++, "Коло стрибка", () -> c.jumpCircle, () -> c.jumpCircle = !c.jumpCircle, cx, a, dt);
                toggle(ctx, i++, "China hat", () -> c.chinaHat, () -> c.chinaHat = !c.chinaHat, cx, a, dt);
                toggle(ctx, i++, "Свій приціл", () -> c.crosshair, () -> c.crosshair = !c.crosshair, cx, a, dt);
                toggle(ctx, i++, "Зум (C)", () -> c.zoom, () -> c.zoom = !c.zoom, cx, a, dt);
                toggle(ctx, i++, "Економ FPS", () -> c.economy, () -> c.economy = !c.economy, cx, a, dt);
            }
            case 2 -> waypointTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 3 -> friendTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 4 -> bindTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 5 -> {
                button(ctx, "Колір: " + Theme.NAMES[Math.floorMod(c.accent, Theme.NAMES.length)], cx, y + 30, 226,
                        mouseX, mouseY, a, () -> c.accent = (c.accent + 1) % Theme.NAMES.length);
                slider(ctx, 0, "R", c.red, cx, y + 53, a);
                slider(ctx, 1, "G", c.green, cx, y + 67, a);
                slider(ctx, 2, "B", c.blue, cx, y + 81, a);
                String[] styles = {"Хрест", "Крапка", "Хрест із крапкою"};
                button(ctx, "Приціл: " + styles[Math.floorMod(c.crosshairStyle, 3)], cx, y + 98, 226,
                        mouseX, mouseY, a, () -> c.crosshairStyle = (c.crosshairStyle + 1) % 3);
                button(ctx, "Звук удару: " + Extras.SOUNDS[Math.floorMod(c.hitSound, 4)], cx, y + 120, 226,
                        mouseX, mouseY, a, () -> {
                            c.hitSound = (c.hitSound + 1) % 4;
                            Extras.playHitSound(client);
                        });
                button(ctx, "Перемістити HUD", cx, y + 142, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new HudEditorScreen()));
                button(ctx, "Розмір меню: " + (c.menuScale <= 0 ? "Авто" : c.menuScale + "%"), cx, y + 164, 226,
                        mouseX, mouseY, a, () -> c.menuScale = c.menuScale <= 0 ? 100 : c.menuScale >= 250 ? 0 : c.menuScale + 25);
                text(ctx, "B: мітка тут", cx, y + 192, Theme.MUTED, a);
                text(ctx, "G: друг під прицілом", cx, y + 204, Theme.MUTED, a);
                text(ctx, "C (тримати): зум", cx, y + 216, Theme.MUTED, a);
                text(ctx, "Правий Shift: меню", cx, y + 228, Theme.MUTED, a);
            }
            case 6 -> {
                String[] presets = {"PvP", "Виживання", "Будівництво"};
                text(ctx, "Готові набори", cx, y + 32, Theme.MUTED, a);
                for (int i = 0; i < 3; i++) {
                    int id = i;
                    button(ctx, presets[i], cx, y + 44 + i * 22, 226, mouseX, mouseY, a, () -> {
                        c.preset(id);
                        Extras.notify("Увімкнено набір: " + presets[id]);
                    });
                }
                text(ctx, "Мої профілі", cx, y + 118, Theme.MUTED, a);
                for (int i = 1; i <= 3; i++) {
                    String slot = String.valueOf(i);
                    int by = y + 108 + i * 22;
                    button(ctx, "Зберегти " + slot, cx, by, 110, mouseX, mouseY, a, () -> {
                        c.saveProfile(slot);
                        Extras.notify("Профіль " + slot + " збережено");
                    });
                    button(ctx, "Завантажити " + slot, cx + 116, by, 110, mouseX, mouseY, a,
                            () -> Extras.notify(c.loadProfile(slot) ? "Профіль " + slot + " увімкнено" : "Профіль порожній"));
                }
            }
            case 7 -> {
                int i = 0;
                toggle(ctx, i++, "Партикли", () -> c.hitParticles, () -> c.hitParticles = !c.hitParticles, cx, a, dt);
                toggle(ctx, i++, "Шкала удару", () -> c.attackBar, () -> c.attackBar = !c.attackBar, cx, a, dt);
                toggle(ctx, i++, "Кулдаун", () -> c.cooldownBar, () -> c.cooldownBar = !c.cooldownBar, cx, a, dt);
                toggle(ctx, i++, "Тотем", () -> c.totemAlert, () -> c.totemAlert = !c.totemAlert, cx, a, dt);
                int count = HitParticles.NAMES.length;
                button(ctx, "‹", cx, y + 78, 20, mouseX, mouseY, a,
                        () -> c.particleType = Math.floorMod(c.particleType - 1, count));
                button(ctx, HitParticles.NAMES[Math.floorMod(c.particleType, count)], cx + 24, y + 78, 178,
                        mouseX, mouseY, a, () -> c.particleType = (c.particleType + 1) % count);
                button(ctx, "›", cx + 206, y + 78, 20, mouseX, mouseY, a,
                        () -> c.particleType = (c.particleType + 1) % count);
                button(ctx, "Кількість: " + HitParticles.AMOUNTS[Math.floorMod(c.particleAmount, 3)], cx, y + 100, 226,
                        mouseX, mouseY, a, () -> c.particleAmount = (c.particleAmount + 1) % 3);
                button(ctx, "Намалювати свій партикл", cx, y + 122, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new ParticleEditorScreen()));
            }
            case 8 -> {
                button(ctx, "Задати час", cx + 146, y + 30, 80, mouseX, mouseY, a, this::applyTime);
                int mode = Math.floorMod(c.timeMode, Tweaks.TIMES.length);
                String timeLabel = mode == Tweaks.TIMES.length - 1 ? "Свій " + Tweaks.clock(c.customTime) : Tweaks.TIMES[mode];
                button(ctx, "Час: " + timeLabel, cx, y + 52, 226, mouseX, mouseY, a,
                        () -> c.timeMode = (c.timeMode + 1) % Tweaks.TIMES.length);
                text(ctx, "Погода (натисни потрібну)", cx, y + 76, Theme.MUTED, a);
                for (int i = 0; i < Tweaks.WEATHER.length; i++) {
                    int id = i;
                    String label = (c.weatherMode == i ? "● " : "") + Tweaks.WEATHER[i];
                    button(ctx, label, cx + (i % 2) * 116, y + 88 + (i / 2) * 20, 110, mouseX, mouseY, a,
                            () -> c.weatherMode = id);
                }
                int ty = y + 134;
                toggleAt(ctx, "Плавн. хотбар", () -> c.smoothHotbar, () -> c.smoothHotbar = !c.smoothHotbar, cx, ty, a, dt);
                toggleAt(ctx, "Плавн. інв.", () -> c.smoothInventory, () -> c.smoothInventory = !c.smoothInventory,
                        cx + 116, ty, a, dt);
                toggleAt(ctx, "Авто-спринт", () -> c.autoSprint, () -> c.autoSprint = !c.autoSprint, cx, ty + 20, a, dt);
                toggleAt(ctx, "Інструмент", () -> c.toolWarning, () -> c.toolWarning = !c.toolWarning, cx + 116, ty + 20, a, dt);
                toggleAt(ctx, "Елітри", () -> c.elytraWarning, () -> c.elytraWarning = !c.elytraWarning, cx, ty + 40, a, dt);
                toggleAt(ctx, "Інв. повний", () -> c.fullWarning, () -> c.fullWarning = !c.fullWarning, cx + 116, ty + 40, a, dt);
                toggleAt(ctx, "Голод", () -> c.hungerWarning, () -> c.hungerWarning = !c.hungerWarning, cx, ty + 60, a, dt);
                toggleAt(ctx, "Перерва", () -> c.breakReminder, () -> c.breakReminder = !c.breakReminder, cx + 116, ty + 60, a, dt);
            }
            case 14 -> {
                toggle(ctx, 0, "Міцність хотбар", () -> c.hotbarWarn, () -> c.hotbarWarn = !c.hotbarWarn, cx, a, dt);
                toggle(ctx, 1, "Підсвітка чату", () -> c.chatHighlight, () -> c.chatHighlight = !c.chatHighlight, cx, a, dt);
                button(ctx, "Форма: " + Minimap.SHAPE_NAMES[Math.floorMod(c.mapShape, 3)], cx, y + 54, 110, mouseX, mouseY, a,
                        () -> c.mapShape = (c.mapShape + 1) % 3);
                button(ctx, "Рамка: " + Minimap.FRAME_NAMES[Math.floorMod(c.mapFrame, 5)], cx + 116, y + 54, 110, mouseX, mouseY, a,
                        () -> c.mapFrame = (c.mapFrame + 1) % 5);
                String[] anims = {"Зсув і масштаб", "З боку", "Збільшення", "Затухання"};
                button(ctx, "Відкриття меню: " + anims[Math.floorMod(c.menuAnim, 4)], cx, y + 76, 226, mouseX, mouseY, a,
                        () -> c.menuAnim = (c.menuAnim + 1) % 4);
                button(ctx, "Редактор плаща", cx, y + 98, 110, mouseX, mouseY, a, () -> client.setScreen(new CapeEditorScreen(this)));
                button(ctx, "Повна карта (M)", cx + 116, y + 98, 110, mouseX, mouseY, a, () -> client.setScreen(new FullMapScreen()));
                text(ctx, "Розкладки HUD (клавіша L перемикає)", cx, y + 126, Theme.MUTED, a);
                for (int i = 1; i <= 3; i++) {
                    String slot = String.valueOf(i);
                    button(ctx, "Зберегти " + slot, cx + (i - 1) * 76, y + 138, 72, mouseX, mouseY, a, () -> {
                        c.saveLayout(slot);
                        Extras.notify("Розкладку " + slot + " збережено");
                    });
                    button(ctx, "Розкладка " + slot, cx + (i - 1) * 76, y + 160, 72, mouseX, mouseY, a,
                            () -> Extras.notify(c.loadLayout(slot) ? "Розкладку " + slot + " увімкнено" : "Розкладка порожня"));
                }
                button(ctx, "Відновити налаштування з копії", cx, y + 186, 226, mouseX, mouseY, a, () -> Backup.restore(client));
                text(ctx, "Копії: config/azurevisuals/backups", cx, y + 210, Theme.MUTED, a);
                button(ctx, "Моди для FPS…", cx, y + 224, 110, mouseX, mouseY, a, () -> client.setScreen(new FpsModsScreen(this)));
                toggleAt(ctx, "Питати при старті", () -> c.fpsPrompt, () -> c.fpsPrompt = !c.fpsPrompt, cx + 116, y + 224, a, dt);
            }
            case 13 -> {
                int i = 0;
                toggle(ctx, i++, "Оновлення", () -> c.updateCheck, () -> c.updateCheck = !c.updateCheck, cx, a, dt);
                toggle(ctx, i++, "Значки ніків", () -> c.nickMarks, () -> c.nickMarks = !c.nickMarks, cx, a, dt);
                toggle(ctx, i++, "Таймери", () -> c.userTimers, () -> c.userTimers = !c.userTimers, cx, a, dt);
                toggle(ctx, i++, "Лог підбору", () -> c.pickupLog, () -> c.pickupLog = !c.pickupLog, cx, a, dt);
                toggle(ctx, i++, "K/D", () -> c.killStats, () -> c.killStats = !c.killStats, cx, a, dt);
                toggle(ctx, i++, "Графік пінгу", () -> c.speedGraph, () -> c.speedGraph = !c.speedGraph, cx, a, dt);
                toggle(ctx, i++, "FOV спринту", () -> c.sprintFov, () -> c.sprintFov = !c.sprintFov, cx, a, dt);
                button(ctx, "Таймери: задати", cx, y + 120, 226, mouseX, mouseY, a, () -> client.setScreen(new TimerScreen(this)));
                button(ctx, "Звук сповіщень: " + Extras.NOTIFY_SOUNDS[Math.floorMod(c.notifySound, Extras.NOTIFY_SOUNDS.length)],
                        cx, y + 142, 226, mouseX, mouseY, a, () -> {
                            c.notifySound = (c.notifySound + 1) % Extras.NOTIFY_SOUNDS.length;
                            Extras.notifySound(client);
                        });
                button(ctx, "Гучність: " + c.notifyVolume + "%", cx, y + 164, 226, mouseX, mouseY, a, () -> {
                    c.notifyVolume = c.notifyVolume >= 100 ? 20 : c.notifyVolume + 20;
                    Extras.notifySound(client);
                });
                button(ctx, "Швидкі налаштування (Правий Ctrl)", cx, y + 186, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new QuickScreen()));
                text(ctx, "Лог підбору: тримай P. K/D рахується за", cx, y + 214, Theme.MUTED, a);
                text(ctx, "добитими ціллями. Графік: пінг і FPS.", cx, y + 226, Theme.MUTED, a);
            }
            case 12 -> {
                int i = 0;
                toggle(ctx, i++, "Радар мобів", () -> c.mapMobs, () -> c.mapMobs = !c.mapMobs, cx, a, dt);
                toggle(ctx, i++, "Голови мобів", () -> c.mapHeads, () -> c.mapHeads = !c.mapHeads, cx, a, dt);
                toggle(ctx, i++, "Нагад. тотем", () -> c.totemRemind, () -> c.totemRemind = !c.totemRemind, cx, a, dt);
                toggle(ctx, i++, "Нотатки", () -> c.notesOn, () -> c.notesOn = !c.notesOn, cx, a, dt);
                toggle(ctx, i++, "Міцність", () -> c.durabilityHud, () -> c.durabilityHud = !c.durabilityHud, cx, a, dt);
                toggle(ctx, i++, "Планувальник", () -> c.planPin, () -> c.planPin = !c.planPin, cx, a, dt);
                button(ctx, "Бібліотека плащів", cx, y + 98, 226, mouseX, mouseY, a, () -> client.setScreen(new CapeScreen(this)));
                button(ctx, "Планувальник матеріалів", cx, y + 120, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new PlannerScreen(this)));
                button(ctx, "Редагувати нотатки", cx, y + 142, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new NotesScreen(this)));
                button(ctx, "Експорт у буфер", cx, y + 164, 110, mouseX, mouseY, a, () -> Features.export(client));
                button(ctx, "Імпорт з буфера", cx + 116, y + 164, 110, mouseX, mouseY, a,
                        () -> Features.importFromClipboard(client));
                button(ctx, "Імпорт за URL", cx + 146, y + 188, 80, mouseX, mouseY, a, () -> {
                    if (!fields.isEmpty()) Features.importFromUrl(client, fields.get(0).getText().trim());
                });
                text(ctx, "Друг ділиться посиланням на JSON (raw GitHub", cx, y + 214, Theme.MUTED, a);
                text(ctx, "чи gist), ти вставляєш його сюди й тиснеш імпорт.", cx, y + 226, Theme.MUTED, a);
            }
            case 11 -> {
                int i = 0;
                toggle(ctx, i++, "Зелені друзі", () -> c.friendGreen, () -> c.friendGreen = !c.friendGreen, cx, a, dt);
                toggle(ctx, i++, "Плащі", () -> c.showCapes, () -> c.showCapes = !c.showCapes, cx, a, dt);
                toggle(ctx, i++, "Підказки крафтів", () -> c.recipeHints, () -> c.recipeHints = !c.recipeHints, cx, a, dt);
                toggle(ctx, i++, "Мітка з івенту", () -> c.eventCoords, () -> c.eventCoords = !c.eventCoords, cx, a, dt);
                toggle(ctx, i++, "Менша рука", () -> c.handSmall, () -> c.handSmall = !c.handSmall, cx, a, dt);
                button(ctx, "Світ івенту: " + EventCoords.WORLDS[Math.floorMod(c.eventDim, EventCoords.WORLDS.length)], cx, y + 98, 226,
                        mouseX, mouseY, a, () -> c.eventDim = (c.eventDim + 1) % EventCoords.WORLDS.length);
                button(ctx, "Анімація удару: " + SwingStyles.NAMES[Math.floorMod(c.swingStyle, SwingStyles.NAMES.length)], cx, y + 120, 226,
                        mouseX, mouseY, a, () -> c.swingStyle = (c.swingStyle + 1) % SwingStyles.NAMES.length);
                button(ctx, "Оновити плащі", cx, y + 142 - 0, 110, mouseX, mouseY, a, () -> {
                    Capes.refresh();
                    Extras.notify("Плащі оновлюються");
                });
                button(ctx, "Зберегти адресу", cx + 116, y + 192, 110, mouseX, mouseY, a, () -> {
                    if (!fields.isEmpty()) c.capesUrl = fields.get(0).getText().trim();
                    c.save();
                    Capes.refresh();
                    Extras.notify("Адресу збережено");
                });
                text(ctx, "Свій плащ: config/azurevisuals/cape.png", cx, y + 218, Theme.MUTED, a);
                text(ctx, "Бібліотека плащів: вкладка «Плюс»", cx, y + 230, Theme.MUTED, a);
                text(ctx, "Підказки крафтів: стрілки вгору/вниз", cx, y + 242, Theme.MUTED, a);
            }
            case 10 -> {
                int i = 0;
                toggle(ctx, i++, "Одяг у Target", () -> c.inspect, () -> c.inspect = !c.inspect, cx, a, dt);
                toggle(ctx, i++, "Урон цифрами", () -> c.damageNumbers, () -> c.damageNumbers = !c.damageNumbers, cx, a, dt);
                toggle(ctx, i++, "Таймери", () -> c.timers, () -> c.timers = !c.timers, cx, a, dt);
                toggle(ctx, i++, "Згадки в чаті", () -> c.mentionAlert, () -> c.mentionAlert = !c.mentionAlert, cx, a, dt);
                toggle(ctx, i++, "Картинка", () -> c.overlay, () -> c.overlay = !c.overlay, cx, a, dt);
                button(ctx, "Журнал чату (Y)", cx, y + 106, 226, mouseX, mouseY, a, () -> client.setScreen(new ChatLogScreen()));
                button(ctx, "Акаунт: " + Accounts.current(), cx, y + 128, 226, mouseX, mouseY, a,
                        () -> client.setScreen(new AccountScreen(this)));
                button(ctx, "Тема меню: " + Theme.MENU_NAMES[Math.floorMod(c.menuTheme, Theme.MENU_NAMES.length)], cx, y + 150, 226,
                        mouseX, mouseY, a, () -> c.menuTheme = (c.menuTheme + 1) % Theme.MENU_NAMES.length);
                button(ctx, "Оновити картинку", cx, y + 172, 226, mouseX, mouseY, a, () -> Extras.notify(Overlay.reload()));
                button(ctx, "Розмір картинки: " + c.overlayScale + "%", cx, y + 194, 226, mouseX, mouseY, a,
                        () -> c.overlayScale = c.overlayScale >= 200 ? 50 : c.overlayScale + 25);
                text(ctx, "Файл: config/azurevisuals/overlay.png", cx, y + 222, Theme.MUTED, a);
            }
            case 9 -> {
                int i = 0;
                toggle(ctx, i++, "Біом", () -> c.infoBiome, () -> c.infoBiome = !c.infoBiome, cx, a, dt);
                toggle(ctx, i++, "Світло", () -> c.infoLight, () -> c.infoLight = !c.infoLight, cx, a, dt);
                toggle(ctx, i++, "Чанк", () -> c.infoChunk, () -> c.infoChunk = !c.infoChunk, cx, a, dt);
                toggle(ctx, i++, "День і час", () -> c.infoDay, () -> c.infoDay = !c.infoDay, cx, a, dt);
                toggle(ctx, i++, "Незер XZ", () -> c.infoNether, () -> c.infoNether = !c.infoNether, cx, a, dt);
                toggle(ctx, i++, "Насичення", () -> c.infoSaturation, () -> c.infoSaturation = !c.infoSaturation, cx, a, dt);
                toggle(ctx, i++, "Вільні слоти", () -> c.infoSlots, () -> c.infoSlots = !c.infoSlots, cx, a, dt);
                toggle(ctx, i++, "К-сть в руці", () -> c.infoHeld, () -> c.infoHeld = !c.infoHeld, cx, a, dt);
                toggle(ctx, i++, "Блок", () -> c.infoBlock, () -> c.infoBlock = !c.infoBlock, cx, a, dt);
                toggle(ctx, i++, "Час у грі", () -> c.infoSession, () -> c.infoSession = !c.infoSession, cx, a, dt);
                toggle(ctx, i++, "Відстань", () -> c.infoDistance, () -> c.infoDistance = !c.infoDistance, cx, a, dt);
                toggle(ctx, i++, "Смерті", () -> c.infoDeaths, () -> c.infoDeaths = !c.infoDeaths, cx, a, dt);
                toggle(ctx, i++, "Пам'ять", () -> c.infoMemory, () -> c.infoMemory = !c.infoMemory, cx, a, dt);
                toggle(ctx, i++, "Напрям", () -> c.infoDirection, () -> c.infoDirection = !c.infoDirection, cx, a, dt);
                toggle(ctx, i++, "Міцність", () -> c.infoDurability, () -> c.infoDurability = !c.infoDurability, cx, a, dt);
                toggle(ctx, i++, "Істоти поруч", () -> c.infoEntities, () -> c.infoEntities = !c.infoEntities, cx, a, dt);
                toggle(ctx, i++, "Відстань цілі", () -> c.infoTargetDist, () -> c.infoTargetDist = !c.infoTargetDist, cx, a, dt);
                text(ctx, "K: секундомір  J: копіювати XYZ  O: сховати HUD", cx, y + 236, Theme.MUTED, a);
            }
        }

        ctx.getMatrices().popMatrix();
        ctx.getMatrices().popMatrix();
        super.render(ctx, rawX, rawY, delta);
    }

    private void waypointTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        button(ctx, "+", cx + 192, y + 30, 34, mx, my, a, this::addWaypoint);
        List<Config.Waypoint> list = Waypoints.here(client);
        scroll = Math.max(0, Math.min(scroll, list.size() - 4));
        for (int i = scroll; i < Math.min(list.size(), scroll + 4); i++) {
            Config.Waypoint w = list.get(i);
            int ry = y + 54 + (i - scroll) * 20;
            Theme.round(ctx, cx, ry, 226, 18, 5, Theme.fade(Theme.CARD, a));
            int catColor = 0xFF000000 | Waypoints.CAT_COLORS[Waypoints.cat(w)];
            Theme.round(ctx, cx + 4, ry + 4, 10, 10, 3, Theme.fade(catColor, a));
            zones.add(new Zone(cx + 2, ry, 16, 18, () -> {
                w.category = (Waypoints.cat(w) + 1) % Waypoints.CAT_NAMES.length;
                Extras.notify("Категорія: " + Waypoints.CAT_NAMES[w.category]);
            }));
            text(ctx, textRenderer.trimToWidth(w.name + " §7" + w.x + " " + w.z, 124), cx + 19, ry + 5,
                    w.pinned ? 0xFFFFD84A : Theme.TEXT, a);
            link(ctx, "Йти", cx + 148, ry, mx, my, a, () -> {
                if (w.pinned) w.pinned = false;
                else Waypoints.pin(w);
            });
            link(ctx, "Дати", cx + 178, ry, mx, my, a, () -> Sharing.share(client, w));
            link(ctx, "✕", cx + 212, ry, mx, my, a, () -> c.waypoints.remove(w));
        }
        if (list.isEmpty()) text(ctx, "Міток ще немає", cx, y + 58, Theme.MUTED, a);
        if (Sharing.pending != null) {
            button(ctx, "Прийняти: " + Sharing.pending.name, cx, y + 138, 226, mx, my, a, Sharing::accept);
        }
        if (Sharing.pending == null) {
            toggleAt(ctx, "Крутити карту", () -> c.mapRotate, () -> c.mapRotate = !c.mapRotate, cx, y + 138, a, dt);
            button(ctx, "Масштаб: " + Minimap.blocks() + " бл.", cx + 116, y + 138, 110, mx, my, a, () -> {
                int[] steps = {40, 64, 88, 112};
                int next = 0;
                for (int i = 0; i < steps.length; i++) if (steps[i] == Minimap.blocks()) next = (i + 1) % steps.length;
                c.mapBlocks = steps[next];
            });
        }
        int ty = y + 162;
        toggleAt(ctx, "Мінікарта", () -> c.minimap, () -> c.minimap = !c.minimap, cx, ty, a, dt);
        toggleAt(ctx, "Стрілка", () -> c.navigation, () -> c.navigation = !c.navigation, cx + 116, ty, a, dt);
        toggleAt(ctx, "Маркер", () -> c.screenMarker, () -> c.screenMarker = !c.screenMarker, cx, ty + 20, a, dt);
        toggleAt(ctx, "Стовп", () -> c.waypointBeam, () -> c.waypointBeam = !c.waypointBeam, cx + 116, ty + 20, a, dt);
        toggleAt(ctx, "Список", () -> c.waypointHud, () -> c.waypointHud = !c.waypointHud, cx, ty + 40, a, dt);
        toggleAt(ctx, "Смерть", () -> c.deathPoint, () -> c.deathPoint = !c.deathPoint, cx + 116, ty + 40, a, dt);
    }

    private void link(DrawContext ctx, String label, int x, int y, int mx, int my, float a, Runnable action) {
        int w = textRenderer.getWidth(label) + 6;
        boolean hover = inside(mx, my, x, y, w, 18);
        text(ctx, label, x + 3, y + 5, hover ? Theme.accent() : Theme.MUTED, a);
        zones.add(new Zone(x, y, w, 18, action));
    }

    private static int listMode = 0;
    private static final String[] LIST_NAMES = {"Друзі ★", "Вороги ✖", "Адміни ♛"};

    private List<String> activeList() {
        Config c = AzureVisuals.config;
        return listMode == 0 ? c.friends : listMode == 1 ? c.enemies : c.staff;
    }

    private void friendTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        List<String> names = activeList();
        button(ctx, "+", cx + 192, y + 30, 34, mx, my, a, this::addFriend);
        clampScroll(names.size());
        for (int i = scroll; i < Math.min(names.size(), scroll + PER_PAGE); i++) {
            String name = names.get(i);
            row(ctx, name, cx, y + 54 + (i - scroll) * 20, mx, my, a, () -> names.remove(name));
        }
        if (names.isEmpty()) text(ctx, "Список порожній", cx, y + 58, Theme.MUTED, a);
        button(ctx, "Список: " + LIST_NAMES[listMode] + "  (натисни)", cx, y + 160, 226, mx, my, a, () -> {
            listMode = (listMode + 1) % 3;
            scroll = 0;
        });
        toggleAt(ctx, "Значки ніків", () -> c.nickMarks, () -> c.nickMarks = !c.nickMarks, cx, y + 182, a, dt);
        toggleAt(ctx, "Зелені друзі", () -> c.friendGreen, () -> c.friendGreen = !c.friendGreen, cx + 116, y + 182, a, dt);
        int ty = y + H - 38;
        toggleAt(ctx, "Кільце", () -> c.friendRing, () -> c.friendRing = !c.friendRing, cx, ty, a, dt);
        toggleAt(ctx, "Список", () -> c.friendHud, () -> c.friendHud = !c.friendHud, cx + 116, ty, a, dt);
    }

    private void bindTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        button(ctx, waitingKey ? "Натисни клавішу (Esc: скасувати)" : "Призначити клавішу", cx, y + 52, 226,
                mx, my, a, this::startBinding);
        clampScroll(c.binds.size());
        for (int i = scroll; i < Math.min(c.binds.size(), scroll + PER_PAGE); i++) {
            Config.Bind b = c.binds.get(i);
            String key = InputUtil.Type.KEYSYM.createFromCode(b.key).getLocalizedText().getString();
            row(ctx, "[" + key + "] " + b.command, cx, y + 76 + (i - scroll) * 20, mx, my, a, () -> c.binds.remove(b));
        }
        toggleAt(ctx, "Бінди увімкнені", () -> c.bindsEnabled, () -> c.bindsEnabled = !c.bindsEnabled,
                cx, y + H - 28, a, dt);
    }

    private float animate(String id, float goal, float dt) {
        float v = knobs.getOrDefault(id, 0f);
        v += (goal - v) * Math.min(1f, dt * 12f);
        knobs.put(id, v);
        return v;
    }

    private void slider(DrawContext ctx, int channel, String label, int value, int x, int y, float a) {
        text(ctx, label, x, y + 1, Theme.MUTED, a);
        int start = x + SLIDER_OFFSET;
        Theme.round(ctx, start, y + 3, SLIDER_WIDTH, 4, 2, Theme.fade(0xFF3A4557, a));
        int knob = start + value * SLIDER_WIDTH / 255;
        Theme.round(ctx, knob - 3, y + 1, 7, 8, 3, Theme.fade(Theme.accent(), a));
        text(ctx, String.valueOf(value), start + SLIDER_WIDTH + 8, y + 1, Theme.TEXT, a);
        sliderY[channel] = y;
    }

    private boolean setSlider(double mx, int channel) {
        int start = left() + SIDE + 8 + SLIDER_OFFSET;
        int value = (int) Math.round((mx - start) * 255.0 / SLIDER_WIDTH);
        value = Math.max(0, Math.min(255, value));
        Config c = AzureVisuals.config;
        if (channel == 0) c.red = value;
        else if (channel == 1) c.green = value;
        else c.blue = value;
        c.accent = Theme.CUSTOM;
        return true;
    }

    private void applyTime() {
        if (fields.isEmpty()) return;
        if (Tweaks.setClock(fields.get(0).getText())) fields.get(0).setText("");
        else Extras.notify("Впиши час так: 18:30");
    }

    private void addWaypoint() {
        if (client.player == null) return;
        int px = client.player.getBlockX();
        int py = client.player.getBlockY();
        int pz = client.player.getBlockZ();
        String coords = fields.get(1).getText().trim();
        if (!coords.isEmpty()) {
            String[] parts = coords.split("[ ,]+");
            try {
                if (parts.length != 3) return;
                px = Integer.parseInt(parts[0]);
                py = Integer.parseInt(parts[1]);
                pz = Integer.parseInt(parts[2]);
            } catch (NumberFormatException e) {
                return;
            }
        }
        Waypoints.add(client, fields.get(0).getText(), px, py, pz);
        fields.get(0).setText("");
        fields.get(1).setText("");
    }

    private void addFriend() {
        String name = fields.get(0).getText().trim();
        List<String> names = activeList();
        if (name.isEmpty() || names.stream().anyMatch(n -> n.equalsIgnoreCase(name))) return;
        names.add(name);
        fields.get(0).setText("");
    }

    private void startBinding() {
        String command = fields.get(0).getText().trim();
        if (command.isEmpty()) return;
        pendingCommand = command;
        waitingKey = true;
        setFocused(null);
    }

    private void switchTab(int index) {
        if (tab == index) return;
        tab = index;
        searchText = "";
        scroll = 0;
        slide = 0f;
        waitingKey = false;
        setFocused(null);
        clearAndInit();
    }

    private void clampScroll(int size) {
        scroll = Math.max(0, Math.min(scroll, size - PER_PAGE));
    }

    private void text(DrawContext ctx, String s, int x, int y, int color, float a) {
        ctx.drawText(textRenderer, s, x, y, Theme.fade(color, Math.max(0.05f, a)), false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void button(DrawContext ctx, String label, int x, int y, int w, int mx, int my, float a, Runnable action) {
        boolean hover = inside(mx, my, x, y, w, 18);
        float glow = animate("button" + x + ":" + y + ":" + w, hover ? 1f : 0f, 1f / 60f);
        Theme.round(ctx, x, y, w, 18, 5, Theme.fade(Theme.CARD, a));
        Theme.round(ctx, x, y, w, 18, 5, Theme.fade(Theme.accent(), 0.3f * glow * a));
        text(ctx, label, x + (w - textRenderer.getWidth(label)) / 2, y + 5, Theme.TEXT, a);
        zones.add(new Zone(x, y, w, 18, action));
    }

    private void row(DrawContext ctx, String label, int x, int y, int mx, int my, float a, Runnable delete) {
        Theme.round(ctx, x, y, 226, 18, 5, Theme.fade(Theme.CARD, a));
        text(ctx, textRenderer.trimToWidth(label, 200), x + 5, y + 5, Theme.TEXT, a);
        boolean hover = inside(mx, my, x + 210, y, 16, 18);
        text(ctx, "✕", x + 215, y + 5, hover ? 0xFFFF5555 : Theme.MUTED, a);
        zones.add(new Zone(x + 210, y, 16, 18, delete));
    }

    private void toggle(DrawContext ctx, int index, String name, BooleanSupplier get, Runnable flip,
                        int cx, float a, float dt) {
        toggleAt(ctx, name, get, flip, cx + (index % 2) * 116, top() + 28 + (index / 2) * 22, a, dt);
    }

    private void toggleAt(DrawContext ctx, String name, BooleanSupplier get, Runnable flip,
                          int x, int y, float a, float dt) {
        float goal = get.getAsBoolean() ? 1f : 0f;
        float k = knobs.getOrDefault(name + tab, goal);
        k += (goal - k) * Math.min(1f, dt * 14f);
        knobs.put(name + tab, k);

        Theme.round(ctx, x, y, 110, 18, 5, Theme.fade(Theme.CARD, a));
        text(ctx, textRenderer.trimToWidth(name, 80), x + 5, y + 5, Theme.TEXT, a);
        int sx = x + 87;
        Theme.round(ctx, sx, y + 5, 18, 8, 4, Theme.fade(get.getAsBoolean() ? Theme.accent() : 0xFF3A4557, a));
        int kx = sx + 1 + Math.round(k * 10);
        Theme.round(ctx, kx, y + 6, 6, 6, 3, Theme.fade(0xFFFFFFFF, a));
        zones.add(new Zone(x, y, 110, 18, flip));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (open < 1f || closing) return false;
        if (click.button() == 0) {
            if (tab == 5) {
                int start = left() + SIDE + 8 + SLIDER_OFFSET;
                for (int i = 0; i < 3; i++) {
                    if (inside(click.x() / uiScale(), click.y() / uiScale(), start - 4, sliderY[i], SLIDER_WIDTH + 8, 11)) {
                        draggingSlider = i;
                        return setSlider(click.x() / uiScale(), i);
                    }
                }
            }
            for (Zone z : new ArrayList<>(zones)) {
                if (inside(click.x() / uiScale(), click.y() / uiScale(), z.x(), z.y(), z.w(), z.h())) {
                    z.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (draggingSlider >= 0) return setSlider(click.x() / uiScale(), draggingSlider);
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        draggingSlider = -1;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (waitingKey) {
            int key = input.key();
            if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_RIGHT_SHIFT && key > 0) {
                AzureVisuals.config.binds.removeIf(b -> b.key == key);
                Config.Bind bind = new Config.Bind();
                bind.key = key;
                bind.command = pendingCommand;
                AzureVisuals.config.binds.add(bind);
                fields.get(0).setText("");
            }
            waitingKey = false;
            return true;
        }
        if (tab == 8 && (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            applyTime();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT && !(getFocused() instanceof TextFieldWidget)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        closing = true;
        setFocused(null);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
