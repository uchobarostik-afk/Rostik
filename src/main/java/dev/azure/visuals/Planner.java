package dev.azure.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Material planner: what is still missing to craft N of an item. */
final class Planner {
    record Row(Item item, int need, int have) {
    }

    /** How many items one craft produces (default 1). */
    private static int perCraft(Item item) {
        if (item == Items.TORCH || item == Items.ARROW) return 4;
        if (item == Items.LADDER) return 3;
        return 1;
    }

    static RecipeHints.Recipe recipe(Item item) {
        for (RecipeHints.Recipe r : RecipeHints.ALL) if (r.result() == item) return r;
        return null;
    }

    static Item selected() {
        String id = AzureVisuals.config.planItem;
        if (id == null || id.isEmpty()) return null;
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null) return null;
        Item item = Registries.ITEM.get(identifier);
        return recipe(item) == null ? null : item;
    }

    static List<Row> compute(MinecraftClient mc, Item item, int count) {
        List<Row> rows = new ArrayList<>();
        RecipeHints.Recipe recipe = recipe(item);
        if (recipe == null || mc.player == null) return rows;
        int crafts = (Math.max(1, count) + perCraft(item) - 1) / perCraft(item);
        Map<Item, Integer> need = new LinkedHashMap<>();
        for (Item part : recipe.grid()) {
            if (part != null) need.merge(part, crafts, Integer::sum);
        }
        // sticks are made from planks: 2 planks give 4 sticks
        Integer sticks = need.remove(Items.STICK);
        if (sticks != null) need.merge(Items.OAK_PLANKS, (sticks + 3) / 4 * 2, Integer::sum);
        for (Map.Entry<Item, Integer> e : need.entrySet()) {
            int have = 0;
            for (int i = 0; i < 36; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (RecipeHints.matches(stack, e.getKey())) have += stack.getCount();
            }
            rows.add(new Row(e.getKey(), e.getValue(), have));
        }
        return rows;
    }

    static String name(Item item) {
        return item == Items.OAK_PLANKS ? "Дошки" : new ItemStack(item).getName().getString();
    }

    /** Pinned list on the HUD. */
    static void render(DrawContext ctx, MinecraftClient mc, boolean editing) {
        Config c = AzureVisuals.config;
        if (!c.planPin) return;
        Item item = selected();
        if (item == null && !editing) return;
        if (item == null) item = Items.CRAFTING_TABLE;
        List<Row> rows = compute(mc, item, c.planCount);
        TextRenderer font = mc.textRenderer;
        int w = 120;
        for (Row r : rows) w = Math.max(w, font.getWidth(name(r.item()) + "  " + r.have() + "/" + r.need()) + 30);
        int[] b = Hud.placeBox(ctx, "planner", 6, ctx.getScaledWindowHeight() / 2, w, rows.size() * 18 + 16);
        Theme.round(ctx, b[0], b[1], b[2], b[3], 4, Theme.BG);
        ctx.fill(b[0], b[1] + 3, b[0] + 2, b[1] + b[3] - 3, Theme.accent());
        ctx.drawText(font, new ItemStack(item).getName().getString() + " ×" + c.planCount, b[0] + 7, b[1] + 4,
                Theme.accent(), true);
        int y = b[1] + 15;
        for (Row r : rows) {
            boolean ok = r.have() >= r.need();
            ctx.drawItem(new ItemStack(r.item()), b[0] + 5, y);
            ctx.drawText(font, name(r.item()) + "  " + r.have() + "/" + r.need(), b[0] + 25, y + 4,
                    ok ? 0xFF4ADE80 : 0xFFFF8A8A, true);
            y += 18;
        }
    }
}
