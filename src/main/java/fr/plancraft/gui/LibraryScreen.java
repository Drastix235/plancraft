package fr.plancraft.gui;

import fr.plancraft.Lang;
import fr.plancraft.placement.PlacementManager;
import fr.plancraft.schematic.Schematic;
import fr.plancraft.schematic.SchematicLibrary;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Écran de la bibliothèque : recherche, catégories, aperçus et matériaux. */
public class LibraryScreen extends Screen {
	private static final int ROW_H = 24;
	private static String lastCategory = SchematicLibrary.ALL;
	private static String lastSearch = "";
	private static String lastSelected;

	private EditBox search;
	private Button categoryButton;
	private Button placeButton;
	private Button adjustButton;
	private List<String> categories = List.of();
	private int categoryIndex;
	private final List<Schematic> filtered = new ArrayList<>();
	private Schematic selected;
	private double scroll;

	// Zones (calculées dans init)
	private int listX, listY, listW, listH;
	private int detailX, detailY, detailW, detailH;

	public LibraryScreen() {
		super(Lang.text("library.title"));
	}

	@Override
	protected void init() {
		categories = SchematicLibrary.categories();
		categoryIndex = Math.max(0, categories.indexOf(lastCategory));

		int margin = 10;
		listX = margin;
		listY = 52;
		listW = Math.min(230, width / 2 - 20);
		listH = height - listY - 36;
		detailX = listX + listW + 10;
		detailY = 30;
		detailW = width - detailX - margin;
		detailH = height - detailY - 36;

		search = new EditBox(font, listX, 28, listW, 18, Lang.text("library.search"));
		search.setHint(Lang.text("library.search_hint"));
		search.setValue(lastSearch);
		search.setResponder(s -> {
			lastSearch = s;
			refilter();
		});
		addRenderableWidget(search);

		categoryButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			categoryIndex = (categoryIndex + 1) % categories.size();
			lastCategory = categories.get(categoryIndex);
			updateCategoryLabel();
			refilter();
		}).bounds(listX, 6, listW, 18).build());
		updateCategoryLabel();

		int by = height - 28;
		int bw = Math.min(118, (width - 2 * margin - 4 * 4) / 5);
		int bx = margin;
		placeButton = addRenderableWidget(Button.builder(Lang.text("library.place"), b -> placeSelected())
				.bounds(bx, by, bw, 20).build());
		bx += bw + 4;
		adjustButton = addRenderableWidget(Button.builder(Lang.text("library.settings"),
				b -> minecraft.gui.setScreen(new PlacementScreen(this))).bounds(bx, by, bw, 20).build());
		bx += bw + 4;
		addRenderableWidget(Button.builder(Lang.text("library.files"),
				b -> FolderOpener.open(SchematicLibrary.userFolder())).bounds(bx, by, bw, 20).build());
		bx += bw + 4;
		addRenderableWidget(Button.builder(Lang.text("library.reload"), b -> {
			SchematicLibrary.reload();
			Previews.clear();
			rebuildWidgets();
		}).bounds(bx, by, bw, 20).build());
		bx += bw + 4;
		addRenderableWidget(Button.builder(Lang.text("library.close"), b -> onClose()).bounds(bx, by, bw, 20).build());

		refilter();
		if (selected == null && lastSelected != null) selected = SchematicLibrary.get(lastSelected);
		if (selected == null && !filtered.isEmpty()) selected = filtered.get(0);
		updateButtons();
	}

	private void updateCategoryLabel() {
		categoryButton.setMessage(Lang.text("library.category", Lang.library(categories.get(categoryIndex))));
	}

	private void updateButtons() {
		placeButton.active = selected != null;
		adjustButton.active = PlacementManager.placement() != null;
	}

	private void refilter() {
		filtered.clear();
		String cat = categories.isEmpty() ? SchematicLibrary.ALL : categories.get(categoryIndex);
		String q = lastSearch.trim().toLowerCase(Locale.ROOT);
		for (Schematic s : SchematicLibrary.all()) {
			if (!cat.equals(SchematicLibrary.ALL) && !s.category.equals(cat)) continue;
			if (!q.isEmpty() && !s.searchText().contains(q)) continue;
			filtered.add(s);
		}
		scroll = Math.max(0, Math.min(scroll, maxScroll()));
	}

	private double maxScroll() {
		return Math.max(0, filtered.size() * ROW_H - listH);
	}

	private void placeSelected() {
		if (selected == null) return;
		PlacementManager.placeInFront(selected);
		onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ entrées

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		if (mx >= listX && mx < listX + listW && my >= listY && my < listY + listH) {
			int i = (int) ((my - listY + scroll) / ROW_H);
			if (i >= 0 && i < filtered.size()) {
				Schematic s = filtered.get(i);
				if (doubleClick && s == selected) {
					placeSelected();
				} else {
					selected = s;
					lastSelected = s.id;
					updateButtons();
				}
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (mx >= listX && mx < listX + listW) {
			scroll = Math.max(0, Math.min(maxScroll(), scroll - sy * ROW_H * 1.5));
			return true;
		}
		return super.mouseScrolled(mx, my, sx, sy);
	}

	// ------------------------------------------------------------------------------------------------ dessin

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, title, detailX + detailW / 2, 10, 0xFFFFFFFF);

		// Liste
		g.fill(listX, listY, listX + listW, listY + listH, 0x90000000);
		g.enableScissor(listX, listY, listX + listW, listY + listH);
		int first = (int) (scroll / ROW_H);
		for (int i = first; i < filtered.size(); i++) {
			int ry = listY + i * ROW_H - (int) scroll;
			if (ry > listY + listH) break;
			Schematic s = filtered.get(i);
			boolean hover = mouseX >= listX && mouseX < listX + listW && mouseY >= ry && mouseY < ry + ROW_H
					&& mouseY >= listY && mouseY < listY + listH;
			if (s == selected) g.fill(listX, ry, listX + listW, ry + ROW_H, 0xC0305080);
			else if (hover) g.fill(listX, ry, listX + listW, ry + ROW_H, 0x60406080);
			g.text(font, font.plainSubstrByWidth(s.displayName(), listW - 10), listX + 5, ry + 3, 0xFFFFFFFF, false);
			String info = s.sizeX + "×" + s.sizeY + "×" + s.sizeZ + " · " + Lang.str("blocks", s.blockCount) + " · " + s.displayCategory();
			g.text(font, font.plainSubstrByWidth(info, listW - 10), listX + 5, ry + 13, 0xFF9AA4B0, false);
		}
		g.disableScissor();
		if (filtered.isEmpty()) {
			g.centeredText(font, Lang.str("library.none"), listX + listW / 2, listY + 20, 0xFFAAAAAA);
		}
		// Barre de défilement
		if (maxScroll() > 0) {
			int barH = Math.max(16, listH * listH / (filtered.size() * ROW_H));
			int barY = listY + (int) ((listH - barH) * (scroll / maxScroll()));
			g.fill(listX + listW - 3, barY, listX + listW, barY + barH, 0xFF8090A0);
		}

		// Détails
		g.fill(detailX, detailY, detailX + detailW, detailY + detailH, 0x90000000);
		if (selected == null) {
			g.centeredText(font, Lang.str("library.pick"), detailX + detailW / 2, detailY + 20, 0xFFAAAAAA);
			return;
		}
		Schematic s = selected;
		int x = detailX + 8, y = detailY + 8;
		g.text(font, s.displayName(), x, y, 0xFF9FD3FF, true);
		y += 12;
		g.text(font, font.plainSubstrByWidth(s.displayCategory() + "  ·  " + Lang.str("library.by", s.author) + (s.builtin ? "" : "  ·  " + Lang.str("library.own_file")), detailW - 16), x, y, 0xFF9AA4B0, false);
		y += 12;
		g.text(font, font.plainSubstrByWidth(s.sizeX + " × " + s.sizeY + " × " + s.sizeZ + " " + Lang.str("library.axes") + "  ·  " + Lang.str("blocks", s.blockCount), detailW - 16), x, y, 0xFFDDDDDD, false);
		y += 12;
		String description = s.displayDescription();
		if (!description.isEmpty()) {
			y = g.textWithWordWrap(font, Component.literal(description), x, y, detailW - 16, 0xFFCCCCCC) + 4;
		}

		// Aperçus
		int pw = (detailW - 24) / 2;
		int ph = Math.max(34, Math.min(110, detailH / 4));
		g.text(font, Lang.str("library.top"), x, y, 0xFF808890, false);
		g.text(font, Lang.str("library.front"), x + pw + 8, y, 0xFF808890, false);
		y += 10;
		Previews.drawTop(g, s, x, y, pw, ph);
		Previews.drawFront(g, s, x + pw + 8, y, pw, ph);
		y += ph + 8;

		// Matériaux
		g.text(font, Lang.str("library.materials", s.totalItems()), x, y, 0xFFFFFFFF, true);
		y += 12;
		int colW = 76;
		int cols = Math.max(1, (detailW - 16) / colW);
		int maxY = detailY + detailH - 18;
		int i = 0;
		for (Object2IntMap.Entry<Item> e : s.materials.object2IntEntrySet()) {
			int cx = x + (i % cols) * colW;
			int cy = y + (i / cols) * 18;
			if (cy > maxY) {
				g.text(font, "…", cx, cy - 4, 0xFFAAAAAA, false);
				break;
			}
			ItemStack stack = e.getKey().getDefaultInstance();
			g.fakeItem(stack, cx, cy);
			g.text(font, "× " + e.getIntValue(), cx + 18, cy + 4, 0xFFEEEEEE, false);
			if (mouseX >= cx && mouseX < cx + colW && mouseY >= cy && mouseY < cy + 16) {
				g.fill(cx, cy, cx + colW - 4, cy + 16, 0x30FFFFFF);
				hoveredItem = stack;
			}
			i++;
		}
		if (hoveredItem != null) {
			String n = hoveredItem.getHoverName().getString();
			int w = font.width(n) + 8;
			g.nextStratum();
			g.fill(mouseX + 8, mouseY - 14, mouseX + 8 + w, mouseY - 2, 0xF0101010);
			g.text(font, n, mouseX + 12, mouseY - 12, 0xFFFFFFFF, false);
			hoveredItem = null;
		}
	}

	private ItemStack hoveredItem;
}
