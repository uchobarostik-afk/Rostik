package dev.azure.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Config {
    public boolean watermark = true, fps = true, coords = true, armor = true, effects = true;
    public boolean targetHud = true, keystrokes = true, clock = true, speed = true;
    public boolean hitParticles = true, trail = true, jumpCircle = true, chinaHat = true, crosshair = true;
    public boolean waypointHud = true, waypointBeam = true, deathPoint = true;
    public boolean friendHud = true;
    public boolean lowHpWarning = true, armorWarning = true, bindsEnabled = true;

    public boolean notifications = true, itemCounter = true, combat = true, animations = true;
    public boolean zoom = true;
    public boolean smoothHotbar = true, smoothInventory = true, autoSprint = false;
    public boolean attackBar = true, cooldownBar = true;
    public boolean toolWarning = true, elytraWarning = true, fullWarning = true, hungerWarning = true;
    public boolean totemAlert = true, breakReminder = false;
    public boolean infoBiome = false, infoLight = false, infoChunk = false, infoDay = false, infoNether = false;
    public boolean infoSaturation = false, infoSlots = false, infoHeld = false, infoBlock = false;
    public boolean infoSession = false, infoDistance = false, infoDeaths = false, infoMemory = false;
    public int particleType = 0, particleAmount = 1, timeMode = 0, weatherMode = 0;
    public int[] drawing = new int[64];
    public int customTime = 6000;
    public int menuScale = 0, menuTheme = 0, overlayScale = 100;
    public boolean inspect = true, damageNumbers = true, timers = true, overlay = false, mentionAlert = true;
    public List<String> nicks = new ArrayList<>();
    public boolean friendGreen = true, showCapes = true, recipeHints = true, eventCoords = true, handSmall = false;
    public int swingStyle = 0, eventDim = 0, mapBlocks = 64;
    public String capesUrl = "";
    public int drawSize = 8;
    public boolean infoDirection = false, infoDurability = false, infoEntities = false, infoTargetDist = false;
    public boolean mapRotate = true;
    public boolean mapMobs = true, mapHeads = true, totemRemind = false, notesOn = false, durabilityHud = true;
    public boolean planPin = false;
    public String capeChoice = "", planItem = "", capesNote = "";
    public int planCount = 1;
    public boolean updateCheck = true, nickMarks = true, userTimers = false, pickupLog = false, killStats = false;
    public boolean speedGraph = false, sprintFov = false;
    public int mapShape = 0, mapFrame = 0, menuAnim = 0, layoutSlot = 0, lastBuild = 0;
    public boolean fpsPrompt = true, favoritesOn = false, friendTint = true, friendChat = true;
    public int killSound = 0, killVolume = 70, friendColor = 0;
    public List<String> favorites = new ArrayList<>();
    public boolean hotbarWarn = true, chatHighlight = false;
    public Map<String, Layout> layouts = new HashMap<>();
    public int notifySound = 0, notifyVolume = 60, capeAnim = 0;
    public List<String> enemies = new ArrayList<>(), staff = new ArrayList<>();
    public String[] noteLines = new String[6];

    // HUD editor: grid, snapping and per-element size
    public boolean hudSnap = true, hpColor = true;
    public int hudGrid = 8;
    public Map<String, Float> hudScale = new HashMap<>();
    // friends: custom mark next to the name in Target HUD, online reminder
    public boolean friendOnline = true;
    public Map<String, String> friendMarks = new HashMap<>();
    // nick above the head: own color and background, friends separately
    public boolean nickStyle = false;
    public int nickColor = 0, nickBg = 0, nickBgAlpha = 60, nickFriendColor = 0, nickFriendBg = 0;
    // hit particles: color and opacity
    public int particleColor = 0, particleAlpha = 100;
    // sky, clouds and stars (client only)
    public int skyColor = 0, cloudColor = 0, starMode = 0;

    public boolean minimap = true, screenMarker = true, navigation = true, economy = false;

    public int accent = 0;
    public int red = 56, green = 189, blue = 248;
    public int hitSound = 0;
    public Map<String, Map<String, Boolean>> profiles = new HashMap<>();
    public int crosshairStyle = 0;

    public List<Waypoint> waypoints = new ArrayList<>();
    public List<String> friends = new ArrayList<>();
    public List<Bind> binds = new ArrayList<>();
    public Map<String, int[]> positions = new HashMap<>();

    public static class Waypoint {
        public String name, world, dimension;
        public int x, y, z;
        public boolean pinned;
        public int category;
    }

    public static class Layout {
        public Map<String, int[]> pos = new HashMap<>();
        public Map<String, Boolean> toggles = new HashMap<>();
        public Map<String, Float> scales = new HashMap<>();
    }

    public void saveLayout(String slot) {
        Layout l = new Layout();
        for (Map.Entry<String, int[]> e : positions.entrySet()) l.pos.put(e.getKey(), e.getValue().clone());
        l.toggles = toggles();
        l.scales = new HashMap<>(hudScale);
        layouts.put(slot, l);
        save();
    }

    public boolean loadLayout(String slot) {
        Layout l = layouts.get(slot);
        if (l == null) return false;
        positions = new HashMap<>();
        for (Map.Entry<String, int[]> e : l.pos.entrySet()) positions.put(e.getKey(), e.getValue().clone());
        apply(l.toggles);
        hudScale = l.scales == null ? new HashMap<>() : new HashMap<>(l.scales);
        save();
        return true;
    }

    public static class Bind {
        public int key;
        public String command;
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("azurevisuals2.json");

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            System.err.println("[AzureVisuals] config load failed: " + e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(this));
        } catch (Exception e) {
            System.err.println("[AzureVisuals] config save failed: " + e);
        }
    }

    private Map<String, Boolean> toggles() {
        Map<String, Boolean> map = new HashMap<>();
        for (var field : Config.class.getFields()) {
            if (field.getType() != boolean.class) continue;
            try {
                map.put(field.getName(), field.getBoolean(this));
            } catch (IllegalAccessException ignored) {
            }
        }
        return map;
    }

    private void apply(Map<String, Boolean> map) {
        for (var field : Config.class.getFields()) {
            Boolean value = map.get(field.getName());
            if (field.getType() != boolean.class || value == null) continue;
            try {
                field.setBoolean(this, value);
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    public void saveProfile(String slot) {
        profiles.put(slot, toggles());
        save();
    }

    public boolean loadProfile(String slot) {
        Map<String, Boolean> map = profiles.get(slot);
        if (map == null) return false;
        apply(map);
        save();
        return true;
    }

    public void preset(int id) {
        apply(new Config().toggles());
        if (id == 1) { // survival
            keystrokes = false;
            combat = false;
            targetHud = false;
            speed = false;
        } else if (id == 2) { // building
            targetHud = false;
            combat = false;
            itemCounter = false;
            hitParticles = false;
            trail = false;
            jumpCircle = false;
        }
        save();
    }


    /** Puts the named settings back to their defaults. Unknown names are ignored. */
    public void resetFields(String... names) {
        Config fresh = new Config();
        for (String name : names) {
            try {
                Field f = Config.class.getField(name);
                f.set(this, f.get(fresh));
            } catch (Exception ignored) {
            }
        }
        save();
    }

    /** Personal data that a full reset leaves alone: lists, notes, drawings, saved profiles. */
    private static final Set<String> KEEP = Set.of("waypoints", "friends", "enemies", "staff", "binds", "nicks", "profiles",
            "layouts", "noteLines", "drawing", "drawSize", "friendMarks", "favorites", "planItem", "planCount", "capesNote",
            "lastBuild", "layoutSlot");

    /** Every setting back to the default. Lists and saved data stay. */
    public void resetAll() {
        Config fresh = new Config();
        for (Field f : Config.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers()) || KEEP.contains(f.getName())) continue;
            try {
                f.set(this, f.get(fresh));
            } catch (Exception ignored) {
            }
        }
        save();
    }

    public static final String[] NICK_COLOR_NAMES = {"Стандартний", "Білий", "Червоний", "Помаранчевий", "Жовтий", "Зелений",
            "Блакитний", "Синій", "Фіолетовий", "Рожевий", "Акцент"};
    /** -1 keeps the game's color, -2 follows the menu accent. */
    private static final int[] NICK_COLORS = {-1, 0xFFFFFF, 0xFF5555, 0xFB923C, 0xFFD84A, 0x55FF55, 0x38BDF8, 0x5B8CFF,
            0xA78BFA, 0xF472B6, -2};
    public static final String[] NICK_BG_NAMES = {"Без фону", "Чорний", "Темно-синій", "Фіолетовий", "Бордовий", "Зелений",
            "Сірий", "Акцент"};
    private static final int[] NICK_BGS = {-1, 0x000000, 0x0B1530, 0x2A1458, 0x4A0E1E, 0x0E3B26, 0x3A3F48, -2};
    public static final String[] MARKS = {"", "★", "♥", "♛", "⚔", "☠", "✔", "⚡", "☘", "♪"};

    private static int pick(int[] table, int index) {
        int v = table[Math.floorMod(index, table.length)];
        return v == -2 ? Theme.rgb() : v;
    }

    /** Color of the nick above the head, or -1 to leave the game's own color. */
    public int nickRgb(String name, int kind) {
        if (nickStyle && kind <= 1) {
            int rgb = pick(NICK_COLORS, kind == 1 ? nickFriendColor : nickColor);
            if (rgb != -1) return rgb;
        }
        if (kind == 1) return friendGreen ? 0x55FF55 : -1;
        return kind == 2 ? 0xFF5555 : kind == 3 ? 0xFFAA00 : -1;
    }

    /** Small mark in front of the nick, empty when there is none. */
    public String nickIcon(String name, int kind) {
        if (kind == 1) {
            String mark = friendMark(name);
            return !mark.isEmpty() ? mark + " " : friendGreen ? "★ " : "";
        }
        return kind == 2 ? "✖ " : kind == 3 ? "♛ " : "";
    }

    /** Background behind the nick as ARGB, or 0 when the nick has none. */
    public int nickBgArgb(int kind) {
        if (!nickStyle || kind > 1) return 0;
        int rgb = pick(NICK_BGS, kind == 1 ? nickFriendBg : nickBg);
        if (rgb == -1) return 0;
        int alpha = Math.max(10, Math.min(100, nickBgAlpha)) * 255 / 100;
        return alpha << 24 | (rgb & 0xFFFFFF);
    }

    public String friendMark(String name) {
        if (name == null || friendMarks == null) return "";
        String mark = friendMarks.get(name.toLowerCase());
        return mark == null ? "" : mark;
    }

    public void setFriendMark(String name, String mark) {
        if (mark == null || mark.isBlank()) friendMarks.remove(name.toLowerCase());
        else friendMarks.put(name.toLowerCase(), mark.trim());
    }

    /** Size of a HUD element, 1 is the normal size. */
    public float scaleOf(String id) {
        Float s = hudScale == null ? null : hudScale.get(id);
        return s == null ? 1f : Math.max(0.5f, Math.min(3f, s));
    }

    public static final int[] FRIEND_COLORS = {0xE03030, 0x3B82F6, 0xFACC15, 0xA855F7, 0xFB923C, 0xFFFFFF, 0xEC4899, 0x14B8A6};
    public static final String[] FRIEND_COLOR_NAMES = {"Червоний", "Синій", "Жовтий", "Фіолетовий", "Помаранчевий", "Білий",
            "Рожевий", "Бірюзовий"};

    public int friendRgb() {
        return FRIEND_COLORS[Math.floorMod(friendColor, FRIEND_COLORS.length)];
    }

    /** 0 none, 1 friend, 2 enemy, 3 staff. */
    public int nickKind(String name) {
        if (isFriend(name)) return 1;
        if (enemies.stream().anyMatch(f -> f.equalsIgnoreCase(name))) return 2;
        if (staff.stream().anyMatch(f -> f.equalsIgnoreCase(name))) return 3;
        return 0;
    }

    public boolean isFriend(String name) {
        return friends.stream().anyMatch(f -> f.equalsIgnoreCase(name));
    }
}
