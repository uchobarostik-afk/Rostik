package dev.azure.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    }

    public void saveLayout(String slot) {
        Layout l = new Layout();
        for (Map.Entry<String, int[]> e : positions.entrySet()) l.pos.put(e.getKey(), e.getValue().clone());
        l.toggles = toggles();
        layouts.put(slot, l);
        save();
    }

    public boolean loadLayout(String slot) {
        Layout l = layouts.get(slot);
        if (l == null) return false;
        positions = new HashMap<>();
        for (Map.Entry<String, int[]> e : l.pos.entrySet()) positions.put(e.getKey(), e.getValue().clone());
        apply(l.toggles);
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
