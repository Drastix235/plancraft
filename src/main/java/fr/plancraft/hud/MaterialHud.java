package fr.plancraft.hud;

import fr.plancraft.Lang;
import fr.plancraft.placement.Placement;
import fr.plancraft.placement.PlacementManager;
import fr.plancraft.placement.Verifier;
import fr.plancraft.schematic.Schematic;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Liste des blocs nécessaires, affichée sur le côté droit de l'écran quand le plan est visible. */
public final class MaterialHud {
	private static final int WIDTH = 168;
	private static final int ROW = 18;
	private static final Map<Item, ItemStack> STACKS = new HashMap<>();

	private record Row(Item item, int total, int missing, int inInventory) {
	}

	private MaterialHud() {
	}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!PlacementManager.isVisible() || mc.player == null || mc.gui.screen() != null) return;
		if (mc.getDebugOverlay().showDebugScreen()) return;
		Placement p = PlacementManager.placement();
		Verifier v = PlacementManager.verifier();
		if (p == null || v == null) return;
		Schematic s = p.schematic;
		Font font = mc.font;

		List<Row> todo = new ArrayList<>();
		int done = 0;
		int totalItems = 0, placedItems = 0;
		for (Object2IntMap.Entry<Item> e : s.materials.object2IntEntrySet()) {
			Item item = e.getKey();
			int total = e.getIntValue();
			int placed = Math.min(total, v.placedOf(item));
			totalItems += total;
			placedItems += placed;
			int missing = total - placed;
			if (missing <= 0) {
				done++;
				continue;
			}
			todo.add(new Row(item, total, missing, PlacementManager.inventoryCount(item)));
		}
		todo.sort((a, b) -> Integer.compare(b.missing, a.missing));

		int screenH = g.guiHeight();
		int x = g.guiWidth() - WIDTH - 4;
		int y = 4;
		int headerH = 34;
		int maxRows = Math.max(1, (screenH - y - headerH - 24) / ROW);
		int shown = Math.min(todo.size(), maxRows);
		int panelH = headerH + shown * ROW + (todo.size() > shown || done > 0 ? 12 : 0) + 4;
		if (todo.isEmpty()) panelH = headerH + 16;

		g.fill(x, y, x + WIDTH, y + panelH, 0xB0101418);
		g.outline(x, y, WIDTH, panelH, 0x6060A0FF);

		// En-tête : nom + progression
		String title = font.plainSubstrByWidth(s.displayName(), WIDTH - 8);
		g.text(font, title, x + 4, y + 4, 0xFF9FD3FF, true);
		int pct = totalItems == 0 ? 100 : (int) Math.floor(placedItems * 100.0 / totalItems);
		String sub = Lang.str("hud.progress", placedItems, totalItems, pct);
		if (!v.firstPassDone()) sub = Lang.str("hud.checking", sub);
		g.text(font, sub, x + 4, y + 15, 0xFFCCCCCC, false);
		int barX = x + 4, barY = y + 26, barW = WIDTH - 8;
		g.fill(barX, barY, barX + barW, barY + 3, 0xFF303540);
		g.fill(barX, barY, barX + barW * pct / 100, barY + 3, pct >= 100 ? 0xFF50E070 : 0xFF4FA3FF);

		int ry = y + headerH;
		if (todo.isEmpty()) {
			g.text(font, Lang.str("hud.finished"), x + 6, ry + 2, 0xFF50E070, true);
			return;
		}
		for (int i = 0; i < shown; i++) {
			Row r = todo.get(i);
			ItemStack stack = STACKS.computeIfAbsent(r.item, Item::getDefaultInstance);
			g.fakeItem(stack, x + 3, ry);
			int color;
			if (r.inInventory >= r.missing) color = 0xFF60E070;       // assez dans l'inventaire
			else if (r.inInventory > 0) color = 0xFFFFD050;           // en partie
			else color = 0xFFFF7070;                                   // rien
			String count = String.valueOf(r.missing);
			int countW = font.width(count);
			String name = font.plainSubstrByWidth(stack.getHoverName().getString(), WIDTH - 30 - countW - 6);
			g.text(font, name, x + 22, ry + 4, 0xFFE8E8E8, false);
			g.text(font, count, x + WIDTH - 4 - countW, ry + 4, color, true);
			ry += ROW;
		}
		List<String> footer = new ArrayList<>();
		if (todo.size() > shown) footer.add(Lang.str("hud.more", todo.size() - shown));
		if (done > 0) footer.add(Lang.str(done > 1 ? "hud.done_many" : "hud.done_one", done));
		if (!footer.isEmpty()) g.text(font, String.join("  ·  ", footer), x + 4, ry + 1, 0xFF8A8F99, false);
	}
}
