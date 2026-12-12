package dev.azure.visuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"HUD", "Візуали", "Карта", "Друзі", "Клавіші", "Стиль", "Профілі", "Удар", "Світ", "Інфо", "Косметика", "Утиліти", "Система"};
    private static final int W = 316, H = 280, SIDE = 70, PER_PAGE = 5, KEY_ROWS = 8;
    private static int tab = 0;
    private static int sub = 0;
    private static final int SLIDER_OFFSET = 14, SLIDER_WIDTH = 180;

    private final int[] sliderY = new int[3];
    private int draggingSlider = -1;

    private record Zone(int x, int y, int w, int h, Runnable action, Runnable right) {
        Zone(int x, int y, int w, int h, Runnable action) {
            this(x, y, w, h, action, null);
        }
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
    private KeyBinding rebinding = null;
    private String pendingCommand = "";

    public MenuScreen() {
        super(Text.literal("Azure Visuals"));
    }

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
        int y = top();
        if (tab == 2 && sub == 0) {
            field(x, y + 48, 90, "Назва", 24);
            field(x + 94, y + 48, 94, "x y z", 40);
        } else if (tab == 3) {
            field(x, y + 30, 188, "Нік", 16);
        } else if (tab == 4 && sub == 0) {
            field(x, y + 48, 226, "/команда", 200);
        } else if (tab == 8) {
            field(x, y + 30, 140, "18:30", 5);
        } else if (tab == 6 && sub == 1) {
            field(x, y + 76, 140, "https://…", 300);
        } else if (tab == 10) {
            field(x, y + 98, 226, "https://…/capes.json", 300);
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

    private boolean showingFavorites() {
        Config c = AzureVisuals.config;
        return c.favoritesOn && searchText.isBlank() && searchField != null && searchField.isFocused();
    }

    private void searchResults(DrawContext ctx, int cx, int y, float a, float dt) {
        Config c = AzureVisuals.config;
        boolean favs = searchText.isBlank();
        String q = searchText.trim().toLowerCase();
        int shown = 0;
        if (favs) text(ctx, "★ Улюблені", cx, y + 28, Theme.MUTED, a);
        for (String[] item : SearchIndex.ITEMS) {
            if (favs ? !c.favorites.contains(item[1]) : !item[0].toLowerCase().contains(q)) continue;
            if (shown >= 20) break;
            tgAt(ctx, item[0], item[1], cx + (shown % 2) * 116, y + (favs ? 40 : 28) + (shown / 2) * 22, a, dt);
            shown++;
        }
        if (shown == 0) {
            note(ctx, favs ? "Поки порожньо. Натисни ПКМ по будь-якому перемикачу, щоб додати його сюди."
                    : "Нічого не знайдено", cx, y + (favs ? 44 : 34), a);
        }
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

    private static final String[] WAYPOINT_SUBS = {"Мітки", "Мінікарта"};
    private static final String[] KEY_SUBS = {"Команди", "Клавіші мода"};
    private static final String[] PROFILE_SUBS = {"Профілі", "Обмін"};

    @Override
    public void render(DrawContext ctx, int rawX, int rawY, float delta) {
        float ui = uiScale();
        int mouseX = (int) (rawX / ui);
        int mouseY = (int) (rawY / ui);
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1_000_000_000f);
        last = now;
        boolean anim = AzureVisuals.config.animations;
        if (anim) {
            open = closing ? Math.max(0f, open - dt * 5f) : Math.min(1f, open + dt * 4f);
            slide = Math.min(1f, slide + dt * 5f);
        } else {
            open = closing ? 0f : 1f;
            slide = 1f;
        }
        if (closing && open <= 0f) {
            AzureVisuals.config.save();
            client.setScreen(null);
            return;
        }
        float ease = 1f - (float) Math.pow(1f - open, 3);
        float slideEase = 1f - (float) Math.pow(1f - slide, 3);
        boolean ready = open >= 1f && !closing;
        boolean searching = !searchText.isBlank() || showingFavorites();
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
            int ty = y + 26 + i * 19;
            int index = i;
            boolean hover = inside(mouseX, mouseY, x + 4, ty, SIDE - 8, 17);
            float glow = animate("tab" + i, i == tab ? 1f : hover ? 0.4f : 0f, dt);
            if (glow > 0.02f) Theme.round(ctx, x + 6, ty, SIDE - 9, 17, 4, Theme.fade(Theme.accent(), 0.3f * glow * ease));
            text(ctx, TABS[i], x + 10, ty + 5, i == tab ? Theme.TEXT : Theme.MUTED, ease);
            zones.add(new Zone(x + 4, ty, SIDE - 8, 17, () -> switchTab(index)));
        }

        int cx = x + SIDE + 8 + (int) ((1f - slideEase) * 14);
        int cy = y + 10;
        float a = ease * Math.max(0.05f, slideEase);
        text(ctx, TABS[tab], cx, cy, Theme.TEXT, a);

        Config c = AzureVisuals.config;
        if (searching) {
            searchResults(ctx, cx, y, a, dt);
        } else switch (tab) {
            case 0 -> hudTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 1 -> visualsTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 2 -> {
                subTabs(ctx, cx, y, mouseX, mouseY, a, WAYPOINT_SUBS);
                if (sub == 0) waypointTab(ctx, cx, y, mouseX, mouseY, a, dt);
                else minimapTab(ctx, cx, y, mouseX, mouseY, a, dt);
            }
            case 3 -> friendTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 4 -> {
                subTabs(ctx, cx, y, mouseX, mouseY, a, KEY_SUBS);
                if (sub == 0) bindTab(ctx, cx, y, mouseX, mouseY, a, dt);
                else modKeysTab(ctx, cx, y, mouseX, mouseY, a);
            }
            case 5 -> styleTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 6 -> {
                subTabs(ctx, cx, y, mouseX, mouseY, a, PROFILE_SUBS);
                if (sub == 0) profilesTab(ctx, cx, y, mouseX, mouseY, a);
                else shareTab(ctx, cx, y, mouseX, mouseY, a);
            }
            case 7 -> combatTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 8 -> worldTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 9 -> infoTab(ctx, cx, y, a, dt);
            case 10 -> cosmeticsTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 11 -> toolsTab(ctx, cx, y, mouseX, mouseY, a, dt);
            case 12 -> systemTab(ctx, cx, y, mouseX, mouseY, a, dt);
        }

        ctx.getMatrices().popMatrix();
        ctx.getMatrices().popMatrix();
        super.render(ctx, rawX, rawY, delta);
    }

    private void subTabs(DrawContext ctx, int cx, int y, int mx, int my, float a, String[] names) {
        int n = names.length;
        int w = (226 - (n - 1) * 6) / n;
        for (int i = 0; i < n; i++) {
            int index = i;
            int bx = cx + i * (w + 6);
            boolean active = i == sub;
            boolean hover = inside(mx, my, bx, y + 26, w, 18);
            Theme.round(ctx, bx, y + 26, w, 18, 5, Theme.fade(active ? Theme.accent() : Theme.CARD, active ? 0.55f * a : a));
            if (hover && !active) Theme.round(ctx, bx, y + 26, w, 18, 5, Theme.fade(Theme.accent(), 0.25f * a));
            String label = textRenderer.trimToWidth(names[i], w - 8);
            text(ctx, label, bx + (w - textRenderer.getWidth(label)) / 2, y + 31, Theme.TEXT, a);
            zones.add(new Zone(bx, y + 26, w, 18, () -> switchSub(index)));
        }
    }

    private void hudTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        String[][] items = {
                {"Watermark", "watermark"}, {"FPS і пінг", "fps"}, {"Координати", "coords"}, {"Ефекти", "effects"},
                {"Броня", "armor"}, {"Target HUD", "targetHud"}, {"Одяг у Target", "inspect"}, {"Клавіші", "keystrokes"},
                {"Годинник", "clock"}, {"Швидкість", "speed"}, {"Мало HP", "lowHpWarning"}, {"Знос броні", "armorWarning"},
                {"Сповіщення", "notifications"}, {"Предмети", "itemCounter"}, {"CPS і комбо", "combat"}, {"Нотатки", "notesOn"},
                {"Графік пінгу", "speedGraph"}, {"Міцність (HUD)", "durabilityHud"}};
        grid(ctx, items, cx, y + 28, a, dt);
        button(ctx, "Перемістити HUD", cx, y + H - 26, 226, mx, my, a, () -> client.setScreen(new HudEditorScreen()));
    }

    private void visualsTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        String[][] items = {
                {"Слід", "trail"}, {"Коло стрибка", "jumpCircle"}, {"China hat", "chinaHat"}, {"Свій приціл", "crosshair"},
                {"Зум", "zoom"}, {"Економ FPS", "economy"}, {"Плавн. хотбар", "smoothHotbar"}, {"Плавн. інвентар", "smoothInventory"},
                {"FOV спринту", "sprintFov"}, {"Картинка", "overlay"}};
        grid(ctx, items, cx, y + 28, a, dt);
        String[] styles = {"Хрест", "Крапка", "Хрест із крапкою"};
        button(ctx, "Приціл: " + styles[Math.floorMod(c.crosshairStyle, 3)], cx, y + 142, 226, mx, my, a,
                () -> c.crosshairStyle = (c.crosshairStyle + 1) % 3);
        button(ctx, "Оновити картинку", cx, y + 164, 110, mx, my, a, () -> Extras.notify(Overlay.reload()));
        button(ctx, "Розмір: " + c.overlayScale + "%", cx + 116, y + 164, 110, mx, my, a,
                () -> c.overlayScale = c.overlayScale >= 200 ? 50 : c.overlayScale + 25);
        note(ctx, "Картинка береться з файлу config/azurevisuals/overlay.png", cx, y + 188, a);
    }

    private void grid(DrawContext ctx, String[][] items, int cx, int y0, float a, float dt) {
        for (int i = 0; i < items.length; i++) {
            tgAt(ctx, items[i][0], items[i][1], cx + (i % 2) * 116, y0 + (i / 2) * 22, a, dt);
        }
    }

    private void waypointTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        button(ctx, "+", cx + 192, y + 48, 34, mx, my, a, this::addWaypoint);
        List<Config.Waypoint> list = Waypoints.here(client);
        scroll = Math.max(0, Math.min(scroll, list.size() - 4));
        for (int i = scroll; i < Math.min(list.size(), scroll + 4); i++) {
            Config.Waypoint w = list.get(i);
            int ry = y + 70 + (i - scroll) * 20;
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
        if (list.isEmpty()) text(ctx, "Міток ще немає", cx, y + 76, Theme.MUTED, a);
        String[][] items = {
                {"Стрілка", "navigation"}, {"Маркер", "screenMarker"}, {"Стовп", "waypointBeam"},
                {"Список міток", "waypointHud"}, {"Мітка смерті", "deathPoint"}, {"Мітка з івенту", "eventCoords"}};
        grid(ctx, items, cx, y + 158, a, dt);
        button(ctx, "Світ івенту: " + EventCoords.WORLDS[Math.floorMod(c.eventDim, EventCoords.WORLDS.length)], cx, y + 224, 226,
                mx, my, a, () -> c.eventDim = (c.eventDim + 1) % EventCoords.WORLDS.length);
        if (Sharing.pending != null) {
            button(ctx, "Прийняти: " + Sharing.pending.name, cx, y + 246, 226, mx, my, a, Sharing::accept);
        }
    }

    private void minimapTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        String[][] items = {{"Мінікарта", "minimap"}, {"Крутити карту", "mapRotate"}, {"Радар мобів", "mapMobs"}, {"Голови мобів", "mapHeads"}};
        grid(ctx, items, cx, y + 52, a, dt);
        button(ctx, "Масштаб: " + Minimap.blocks() + " бл.", cx, y + 102, 110, mx, my, a, () -> {
            int[] steps = {40, 64, 88, 112};
            int next = 0;
            for (int i = 0; i < steps.length; i++) if (steps[i] == Minimap.blocks()) next = (i + 1) % steps.length;
            c.mapBlocks = steps[next];
        });
        button(ctx, "Форма: " + Minimap.SHAPE_NAMES[Math.floorMod(c.mapShape, 3)], cx + 116, y + 102, 110, mx, my, a,
                () -> c.mapShape = (c.mapShape + 1) % 3);
        button(ctx, "Рамка: " + Minimap.FRAME_NAMES[Math.floorMod(c.mapFrame, 5)], cx, y + 124, 110, mx, my, a,
                () -> c.mapFrame = (c.mapFrame + 1) % 5);
        button(ctx, "Повна карта", cx + 116, y + 124, 110, mx, my, a, () -> client.setScreen(new FullMapScreen()));
        note(ctx, "Обертання працює лише для круглої форми. Повну карту відкриває клавіша зі вкладки «Клавіші».", cx, y + 152, a);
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
        scroll = Math.max(0, Math.min(scroll, names.size() - 4));
        for (int i = scroll; i < Math.min(names.size(), scroll + 4); i++) {
            String name = names.get(i);
            row(ctx, name, cx, y + 52 + (i - scroll) * 20, mx, my, a, () -> names.remove(name));
        }
        if (names.isEmpty()) text(ctx, "Список порожній", cx, y + 56, Theme.MUTED, a);
        button(ctx, "Список: " + LIST_NAMES[listMode], cx, y + 134, 226, mx, my, a, () -> {
            listMode = (listMode + 1) % 3;
            scroll = 0;
        });
        String[][] items = {{"Значки ніків", "nickMarks"}, {"Зелені ніки", "friendGreen"}, {"Список друзів", "friendHud"},
                {"Колір у чаті", "friendChat"}, {"Колір броні", "friendTint"}};
        grid(ctx, items, cx, y + 158, a, dt);
        int swatch = 0xFF000000 | c.friendRgb();
        button(ctx, "Колір друзів: " + Config.FRIEND_COLOR_NAMES[Math.floorMod(c.friendColor, Config.FRIEND_COLOR_NAMES.length)],
                cx, y + 224, 206, mx, my, a, () -> c.friendColor = (c.friendColor + 1) % Config.FRIEND_COLOR_NAMES.length);
        Theme.round(ctx, cx + 210, y + 224, 16, 18, 4, Theme.fade(swatch, a));
        note(ctx, "Нік друга — зелений. Колір обирає броню в Target HUD і текст друга в чаті.", cx, y + 246, a);
    }

    private void bindTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        button(ctx, waitingKey ? "Натисни клавішу (Esc — скасувати)" : "Призначити клавішу на команду", cx, y + 70, 226,
                mx, my, a, this::startBinding);
        clampScroll(c.binds.size());
        for (int i = scroll; i < Math.min(c.binds.size(), scroll + PER_PAGE); i++) {
            Config.Bind b = c.binds.get(i);
            String key = InputUtil.Type.KEYSYM.createFromCode(b.key).getLocalizedText().getString();
            row(ctx, "[" + key + "] " + b.command, cx, y + 94 + (i - scroll) * 20, mx, my, a, () -> c.binds.remove(b));
        }
        tgAt(ctx, "Бінди увімкнені", "bindsEnabled", cx, y + H - 28, a, dt);
    }

    private void modKeysTab(DrawContext ctx, int cx, int y, int mx, int my, float a) {
        List<KeyBinding> keys = AzureVisuals.KEYS;
        scroll = Math.max(0, Math.min(scroll, keys.size() - KEY_ROWS));
        for (int i = scroll; i < Math.min(keys.size(), scroll + KEY_ROWS); i++) {
            KeyBinding binding = keys.get(i);
            int ry = y + 50 + (i - scroll) * 20;
            boolean waiting = rebinding == binding;
            boolean hover = inside(mx, my, cx, ry, 226, 18);
            Theme.round(ctx, cx, ry, 226, 18, 5, Theme.fade(Theme.CARD, a));
            if (hover || waiting) Theme.round(ctx, cx, ry, 226, 18, 5, Theme.fade(Theme.accent(), (waiting ? 0.45f : 0.25f) * a));
            String name = Text.translatable(AzureVisuals.KEY_NAMES.getOrDefault(binding, "key.azurevisuals.menu")).getString();
            text(ctx, textRenderer.trimToWidth(name, 130), cx + 5, ry + 5, Theme.TEXT, a);
            String keyName = waiting ? "натисни…" : binding.getBoundKeyLocalizedText().getString();
            keyName = textRenderer.trimToWidth(keyName, 80);
            text(ctx, keyName, cx + 222 - textRenderer.getWidth(keyName), ry + 5, waiting ? Theme.accent() : Theme.MUTED, a);
            zones.add(new Zone(cx, ry, 226, 18, () -> rebinding = binding));
        }
        note(ctx, "Клік — змінити клавішу. Esc — скасувати, Delete — зняти. Колесо — гортати.", cx, y + 214, a);
    }

    private void styleTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        button(ctx, "Колір: " + Theme.NAMES[Math.floorMod(c.accent, Theme.NAMES.length)], cx, y + 30, 226,
                mx, my, a, () -> c.accent = (c.accent + 1) % Theme.NAMES.length);
        slider(ctx, 0, "R", c.red, cx, y + 53, a);
        slider(ctx, 1, "G", c.green, cx, y + 67, a);
        slider(ctx, 2, "B", c.blue, cx, y + 81, a);
        button(ctx, "Тема меню: " + Theme.MENU_NAMES[Math.floorMod(c.menuTheme, Theme.MENU_NAMES.length)], cx, y + 100, 226,
                mx, my, a, () -> c.menuTheme = (c.menuTheme + 1) % Theme.MENU_NAMES.length);
        String[] anims = {"Зсув і масштаб", "З боку", "Збільшення", "Затухання"};
        button(ctx, "Відкриття: " + anims[Math.floorMod(c.menuAnim, 4)], cx, y + 122, 226, mx, my, a,
                () -> c.menuAnim = (c.menuAnim + 1) % 4);
        button(ctx, "Розмір меню: " + (c.menuScale <= 0 ? "Авто" : c.menuScale + "%"), cx, y + 144, 226,
                mx, my, a, () -> c.menuScale = c.menuScale <= 0 ? 100 : c.menuScale >= 250 ? 0 : c.menuScale + 25);
        tgAt(ctx, "Анімації GUI", "animations", cx, y + 168, a, dt);
        note(ctx, "Вимкни анімації, щоб меню й панелі з'являлися й зникали миттєво.", cx, y + 192, a);
    }

    private void profilesTab(DrawContext ctx, int cx, int y, int mx, int my, float a) {
        Config c = AzureVisuals.config;
        String[] presets = {"PvP", "Виживання", "Будівництво"};
        for (int i = 0; i < 3; i++) {
            int id = i;
            button(ctx, "Набір: " + presets[i], cx + (i % 2) * 116, y + 50 + (i / 2) * 20, i == 2 ? 226 : 110, mx, my, a, () -> {
                c.preset(id);
                Extras.notify("Увімкнено набір: " + presets[id]);
            });
        }
        text(ctx, "Мої профілі", cx, y + 100, Theme.MUTED, a);
        for (int i = 1; i <= 3; i++) {
            String slot = String.valueOf(i);
            int by = y + 100 + i * 20;
            button(ctx, "Зберегти " + slot, cx, by, 110, mx, my, a, () -> {
                c.saveProfile(slot);
                Extras.notify("Профіль " + slot + " збережено");
            });
            button(ctx, "Завантажити " + slot, cx + 116, by, 110, mx, my, a,
                    () -> Extras.notify(c.loadProfile(slot) ? "Профіль " + slot + " увімкнено" : "Профіль порожній"));
        }
        text(ctx, "Розкладки HUD", cx, y + 184, Theme.MUTED, a);
        for (int i = 1; i <= 3; i++) {
            String slot = String.valueOf(i);
            button(ctx, "Зберегти " + slot, cx + (i - 1) * 76, y + 196, 72, mx, my, a, () -> {
                c.saveLayout(slot);
                Extras.notify("Розкладку " + slot + " збережено");
            });
            button(ctx, "Розкладка " + slot, cx + (i - 1) * 76, y + 216, 72, mx, my, a,
                    () -> Extras.notify(c.loadLayout(slot) ? "Розкладку " + slot + " увімкнено" : "Розкладка порожня"));
        }
        note(ctx, "Розкладки перемикає клавіша зі вкладки «Клавіші».", cx, y + 240, a);
    }

    private void shareTab(DrawContext ctx, int cx, int y, int mx, int my, float a) {
        button(ctx, "Експорт у буфер", cx, y + 52, 110, mx, my, a, () -> Features.export(client));
        button(ctx, "Імпорт з буфера", cx + 116, y + 52, 110, mx, my, a, () -> Features.importFromClipboard(client));
        button(ctx, "Імпорт", cx + 146, y + 76, 80, mx, my, a, () -> {
            if (!fields.isEmpty()) Features.importFromUrl(client, fields.get(0).getText().trim());
        });
        note(ctx, "Встав посилання на JSON (raw GitHub або gist) і натисни «Імпорт».", cx, y + 100, a);
        button(ctx, "Відновити налаштування з копії", cx, y + 140, 226, mx, my, a, () -> Backup.restore(client));
        note(ctx, "Копії лежать у config/azurevisuals/backups.", cx, y + 164, a);
    }

    private void combatTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        String[][] items = {{"Партикли", "hitParticles"}, {"Шкала удару", "attackBar"}, {"Кулдаун", "cooldownBar"},
                {"Тотем", "totemAlert"}, {"Урон цифрами", "damageNumbers"}, {"Менша рука", "handSmall"}, {"K/D", "killStats"}};
        grid(ctx, items, cx, y + 28, a, dt);
        int count = HitParticles.NAMES.length;
        button(ctx, "‹", cx, y + 118, 20, mx, my, a, () -> c.particleType = Math.floorMod(c.particleType - 1, count));
        button(ctx, HitParticles.NAMES[Math.floorMod(c.particleType, count)], cx + 24, y + 118, 178, mx, my, a,
                () -> c.particleType = (c.particleType + 1) % count);
        button(ctx, "›", cx + 206, y + 118, 20, mx, my, a, () -> c.particleType = (c.particleType + 1) % count);
        button(ctx, "Кількість: " + HitParticles.AMOUNTS[Math.floorMod(c.particleAmount, 3)], cx, y + 140, 110, mx, my, a,
                () -> c.particleAmount = (c.particleAmount + 1) % 3);
        button(ctx, "Свій партикл", cx + 116, y + 140, 110, mx, my, a, () -> client.setScreen(new ParticleEditorScreen()));
        button(ctx, "Анімація удару: " + SwingStyles.NAMES[Math.floorMod(c.swingStyle, SwingStyles.NAMES.length)], cx, y + 162, 226,
                mx, my, a, () -> c.swingStyle = (c.swingStyle + 1) % SwingStyles.NAMES.length);
        button(ctx, "Звук удару: " + Extras.SOUNDS[Math.floorMod(c.hitSound, 4)], cx, y + 184, 226, mx, my, a, () -> {
            c.hitSound = (c.hitSound + 1) % 4;
            Extras.playHitSound(client);
        });
        button(ctx, "Вбивство: " + KillSound.NAMES[Math.floorMod(c.killSound, KillSound.NAMES.length)], cx, y + 206, 150, mx, my, a, () -> {
            c.killSound = (c.killSound + 1) % KillSound.NAMES.length;
            KillSound.play(client);
        });
        button(ctx, "Гучн.: " + c.killVolume + "%", cx + 154, y + 206, 72, mx, my, a, () -> {
            c.killVolume = c.killVolume >= 100 ? 20 : c.killVolume + 20;
            KillSound.play(client);
        });
        int ny = y + 230;
        if (c.killSound == KillSound.NAMES.length - 1) {
            ny += note(ctx, "Свій звук: файл config/azurevisuals/kill.wav (тільки WAV).", cx, ny, a);
        }
        if (c.swingStyle > 0) {
            note(ctx, SwingStyles.seen ? "Анімація удару працює." : "Анімація ще не спрацювала — махни рукою в грі.", cx, ny, a);
        }
    }

    private void worldTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        button(ctx, "Задати час", cx + 146, y + 30, 80, mx, my, a, this::applyTime);
        int mode = Math.floorMod(c.timeMode, Tweaks.TIMES.length);
        String timeLabel = mode == Tweaks.TIMES.length - 1 ? "Свій " + Tweaks.clock(c.customTime) : Tweaks.TIMES[mode];
        button(ctx, "Час: " + timeLabel, cx, y + 52, 226, mx, my, a, () -> c.timeMode = (c.timeMode + 1) % Tweaks.TIMES.length);
        text(ctx, "Погода", cx, y + 76, Theme.MUTED, a);
        for (int i = 0; i < Tweaks.WEATHER.length; i++) {
            int id = i;
            String label = (c.weatherMode == i ? "● " : "") + Tweaks.WEATHER[i];
            button(ctx, label, cx + (i % 2) * 116, y + 88 + (i / 2) * 20, 110, mx, my, a, () -> c.weatherMode = id);
        }
        String[][] items = {{"Авто-спринт", "autoSprint"}, {"Інструмент", "toolWarning"}, {"Елітри", "elytraWarning"},
                {"Інв. повний", "fullWarning"}, {"Голод", "hungerWarning"}, {"Перерва", "breakReminder"}};
        grid(ctx, items, cx, y + 138, a, dt);
    }

    private void infoTab(DrawContext ctx, int cx, int y, float a, float dt) {
        String[][] items = {{"Біом", "infoBiome"}, {"Світло", "infoLight"}, {"Чанк", "infoChunk"}, {"День і час", "infoDay"},
                {"Незер XZ", "infoNether"}, {"Насичення", "infoSaturation"}, {"Вільні слоти", "infoSlots"}, {"К-сть в руці", "infoHeld"},
                {"Блок", "infoBlock"}, {"Час у грі", "infoSession"}, {"Відстань", "infoDistance"}, {"Смерті", "infoDeaths"},
                {"Пам'ять", "infoMemory"}, {"Напрям", "infoDirection"}, {"Міцність в руці", "infoDurability"},
                {"Істоти поруч", "infoEntities"}, {"Відстань цілі", "infoTargetDist"}};
        grid(ctx, items, cx, y + 28, a, dt);
        note(ctx, "Секундомір, копіювання XYZ і сховати HUD — клавіші у вкладці «Клавіші».", cx, y + 230, a);
    }

    private void cosmeticsTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        tgAt(ctx, "Плащі", "showCapes", cx, y + 28, a, dt);
        button(ctx, "Бібліотека плащів", cx, y + 52, 110, mx, my, a, () -> client.setScreen(new CapeScreen(this)));
        button(ctx, "Редактор плаща", cx + 116, y + 52, 110, mx, my, a, () -> client.setScreen(new CapeEditorScreen(this)));
        button(ctx, "Оновити плащі", cx, y + 74, 226, mx, my, a, () -> {
            Capes.refresh();
            Extras.notify("Плащі оновлюються");
        });
        text(ctx, "Адреса capes.json", cx, y + 88 - 0, Theme.MUTED, a);
        button(ctx, "Зберегти адресу", cx, y + 122, 226, mx, my, a, () -> {
            if (!fields.isEmpty()) c.capesUrl = fields.get(0).getText().trim();
            c.save();
            Capes.refresh();
            Extras.notify("Адресу збережено");
        });
        note(ctx, "Свій плащ: файл config/azurevisuals/cape.png. Інші гравці бачать його, лише якщо вони є у списку capes.json.", cx, y + 148, a);
    }

    private void toolsTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        String[][] items = {{"Підказки крафтів", "recipeHints"}, {"Планувальник у HUD", "planPin"}, {"Мої таймери", "userTimers"},
                {"Лог підбору", "pickupLog"}, {"Нагад. тотем", "totemRemind"}, {"Міцність хотбар", "hotbarWarn"},
                {"Згадки в чаті", "mentionAlert"}, {"Підсвітка чату", "chatHighlight"}, {"Таймери (HUD)", "timers"}};
        grid(ctx, items, cx, y + 28, a, dt);
        button(ctx, "Планувальник", cx, y + 142, 110, mx, my, a, () -> client.setScreen(new PlannerScreen(this)));
        button(ctx, "Нотатки", cx + 116, y + 142, 110, mx, my, a, () -> client.setScreen(new NotesScreen(this)));
        button(ctx, "Таймери: задати", cx, y + 164, 110, mx, my, a, () -> client.setScreen(new TimerScreen(this)));
        button(ctx, "Журнал чату", cx + 116, y + 164, 110, mx, my, a, () -> client.setScreen(new ChatLogScreen()));
        button(ctx, "Швидкі налаштування", cx, y + 186, 226, mx, my, a, () -> client.setScreen(new QuickScreen()));
        note(ctx, "Лог підбору показується, поки тримаєш клавішу з вкладки «Клавіші». Швидкі налаштування закриваються тією ж клавішею.", cx, y + 212, a);
    }

    private void systemTab(DrawContext ctx, int cx, int y, int mx, int my, float a, float dt) {
        Config c = AzureVisuals.config;
        String[][] items = {{"Перевірка оновлень", "updateCheck"}, {"Моди для FPS", "fpsPrompt"}, {"Улюблені (ПКМ)", "favoritesOn"}};
        grid(ctx, items, cx, y + 28, a, dt);
        button(ctx, "Звук сповіщень: " + Extras.NOTIFY_SOUNDS[Math.floorMod(c.notifySound, Extras.NOTIFY_SOUNDS.length)],
                cx, y + 78, 226, mx, my, a, () -> {
                    c.notifySound = (c.notifySound + 1) % Extras.NOTIFY_SOUNDS.length;
                    Extras.notifySound(client);
                });
        button(ctx, "Гучність: " + c.notifyVolume + "%", cx, y + 100, 226, mx, my, a, () -> {
            c.notifyVolume = c.notifyVolume >= 100 ? 20 : c.notifyVolume + 20;
            Extras.notifySound(client);
        });
        button(ctx, "Акаунт: " + Accounts.current(), cx, y + 122, 226, mx, my, a, () -> client.setScreen(new AccountScreen(this)));
        button(ctx, "Моди для FPS…", cx, y + 144, 226, mx, my, a, () -> client.setScreen(new FpsModsScreen(this)));
        note(ctx, c.favoritesOn ? "Улюблені: ПКМ по перемикачу, потім клік у пошук."
                : "Увімкни «Улюблені», щоб додавати функції правим кліком.", cx, y + 170, a);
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

    private void switchSub(int index) {
        if (sub == index) return;
        sub = index;
        scroll = 0;
        waitingKey = false;
        rebinding = null;
        setFocused(null);
        clearAndInit();
    }

    private void switchTab(int index) {
        if (tab == index) return;
        tab = index;
        sub = 0;
        searchText = "";
        scroll = 0;
        slide = 0f;
        waitingKey = false;
        rebinding = null;
        setFocused(null);
        clearAndInit();
    }

    private void clampScroll(int size) {
        scroll = Math.max(0, Math.min(scroll, size - PER_PAGE));
    }

    private void text(DrawContext ctx, String s, int x, int y, int color, float a) {
        ctx.drawText(textRenderer, s, x, y, Theme.fade(color, Math.max(0.05f, a)), false);
    }

    /** Muted text that wraps inside the 226px content column. Returns its height. */
    private int note(DrawContext ctx, String s, int x, int y, float a) {
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(s), 226);
        int i = 0;
        for (OrderedText line : lines) {
            ctx.drawText(textRenderer, line, x, y + i * 10, Theme.fade(Theme.MUTED, Math.max(0.05f, a)), false);
            i++;
        }
        return lines.size() * 10;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void button(DrawContext ctx, String label, int x, int y, int w, int mx, int my, float a, Runnable action) {
        boolean hover = inside(mx, my, x, y, w, 18);
        float glow = animate("button" + x + ":" + y + ":" + w, hover ? 1f : 0f, 1f / 60f);
        Theme.round(ctx, x, y, w, 18, 5, Theme.fade(Theme.CARD, a));
        Theme.round(ctx, x, y, w, 18, 5, Theme.fade(Theme.accent(), 0.3f * glow * a));
        String shown = textRenderer.trimToWidth(label, w - 8);
        text(ctx, shown, x + (w - textRenderer.getWidth(shown)) / 2, y + 5, Theme.TEXT, a);
        zones.add(new Zone(x, y, w, 18, action));
    }

    private void row(DrawContext ctx, String label, int x, int y, int mx, int my, float a, Runnable delete) {
        Theme.round(ctx, x, y, 226, 18, 5, Theme.fade(Theme.CARD, a));
        text(ctx, textRenderer.trimToWidth(label, 200), x + 5, y + 5, Theme.TEXT, a);
        boolean hover = inside(mx, my, x + 210, y, 16, 18);
        text(ctx, "✕", x + 215, y + 5, hover ? 0xFFFF5555 : Theme.MUTED, a);
        zones.add(new Zone(x + 210, y, 16, 18, delete));
    }

    private void tgAt(DrawContext ctx, String name, String field, int x, int y, float a, float dt) {
        Config c = AzureVisuals.config;
        boolean on = flag(field);
        boolean fav = c.favorites.contains(field);
        float goal = on ? 1f : 0f;
        float k = knobs.getOrDefault("t" + field, goal);
        k += (goal - k) * Math.min(1f, dt * 14f);
        knobs.put("t" + field, k);

        Theme.round(ctx, x, y, 110, 18, 5, Theme.fade(Theme.CARD, a));
        String shown = textRenderer.trimToWidth(name, fav ? 68 : 78);
        if (fav) text(ctx, "★", x + 4, y + 5, 0xFFFFD84A, a);
        text(ctx, shown, x + (fav ? 13 : 5), y + 5, Theme.TEXT, a);
        int sx = x + 87;
        Theme.round(ctx, sx, y + 5, 18, 8, 4, Theme.fade(on ? Theme.accent() : 0xFF3A4557, a));
        int kx = sx + 1 + Math.round(k * 10);
        Theme.round(ctx, kx, y + 6, 6, 6, 3, Theme.fade(0xFFFFFFFF, a));
        Runnable right = !c.favoritesOn ? null : () -> {
            if (!c.favorites.remove(field)) c.favorites.add(field);
            Extras.notify(c.favorites.contains(field) ? "★ Додано в улюблені: " + name : "Прибрано з улюблених: " + name);
        };
        zones.add(new Zone(x, y, 110, 18, () -> flip(field), right));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (open < 1f || closing) return false;
        double lx = click.x() / uiScale();
        double ly = click.y() / uiScale();
        if (searchField != null && searchField.isFocused() && !searchField.isMouseOver(click.x(), click.y())) {
            searchField.setFocused(false);
            if (getFocused() == searchField) setFocused(null);
        }
        if (click.button() == 0) {
            if (rebinding != null) rebinding = null;
            if (tab == 5) {
                int start = left() + SIDE + 8 + SLIDER_OFFSET;
                for (int i = 0; i < 3; i++) {
                    if (inside(lx, ly, start - 4, sliderY[i], SLIDER_WIDTH + 8, 11)) {
                        draggingSlider = i;
                        return setSlider(lx, i);
                    }
                }
            }
            for (Zone z : new ArrayList<>(zones)) {
                if (inside(lx, ly, z.x(), z.y(), z.w(), z.h())) {
                    z.action().run();
                    return true;
                }
            }
        } else if (click.button() == 1) {
            for (Zone z : new ArrayList<>(zones)) {
                if (z.right() != null && inside(lx, ly, z.x(), z.y(), z.w(), z.h())) {
                    z.right().run();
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
        if (rebinding != null) {
            int key = input.key();
            KeyBinding target = rebinding;
            rebinding = null;
            if (key != GLFW.GLFW_KEY_ESCAPE) {
                InputUtil.Key bound = key == GLFW.GLFW_KEY_DELETE ? InputUtil.UNKNOWN_KEY : InputUtil.Type.KEYSYM.createFromCode(key);
                target.setBoundKey(bound);
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            return true;
        }
        if (waitingKey) {
            int key = input.key();
            if (key != GLFW.GLFW_KEY_ESCAPE && key != AzureVisuals.codeOf(AzureVisuals.menuKeyBinding) && key > 0) {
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
        if (input.key() == AzureVisuals.codeOf(AzureVisuals.menuKeyBinding) && !(getFocused() instanceof TextFieldWidget)) {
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
