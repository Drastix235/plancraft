package fr.plancraft.gui;

import fr.plancraft.Lang;
import fr.plancraft.placement.LayerFilter;
import fr.plancraft.placement.Placement;
import fr.plancraft.placement.PlacementManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Réglages fins du plan placé : position, rotation, miroir, couches, visibilité. Le jeu reste visible derrière. */
public class PlacementScreen extends Screen {
	private final Screen parent;
	private Button visibilityButton;
	private Button layerModeButton;

	public PlacementScreen(Screen parent) {
		super(Lang.text("placement.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Placement p = PlacementManager.placement();
		int cx = width / 2;
		int y = height / 2 - 70;
		if (p == null) {
			addRenderableWidget(Button.builder(Lang.text("placement.open_library"),
					b -> minecraft.gui.setScreen(new LibraryScreen())).bounds(cx - 80, y + 40, 160, 20).build());
			return;
		}
		// Déplacements (Maj = 10 blocs)
		String[] labels = {"X", "Y", "Z"};
		for (int a = 0; a < 3; a++) {
			final int axis = a;
			int ry = y + a * 24;
			addRenderableWidget(Button.builder(Component.literal("◀ " + labels[a] + " −"), b -> nudge(axis, -1))
					.bounds(cx - 155, ry, 70, 20).build());
			addRenderableWidget(Button.builder(Component.literal(labels[a] + " + ▶"), b -> nudge(axis, 1))
					.bounds(cx - 80, ry, 70, 20).build());
		}
		addRenderableWidget(Button.builder(Lang.text("placement.move_here"), b -> PlacementManager.moveToTarget())
				.bounds(cx + 5, y, 150, 20).build());
		addRenderableWidget(Button.builder(Lang.text("placement.rotate"), b -> PlacementManager.rotate())
				.bounds(cx + 5, y + 24, 73, 20).build());
		addRenderableWidget(Button.builder(Lang.text("placement.mirror"), b -> PlacementManager.toggleMirror())
				.bounds(cx + 82, y + 24, 73, 20).build());
		visibilityButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			if (PlacementManager.isVisible()) PlacementManager.hide();
			else PlacementManager.show();
			refreshLabels();
		}).bounds(cx + 5, y + 48, 150, 20).build());

		// Couches
		int ly = y + 84;
		layerModeButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			LayerFilter f = PlacementManager.layerFilter();
			LayerFilter.Mode next = LayerFilter.Mode.values()[(f.mode().ordinal() + 1) % LayerFilter.Mode.values().length];
			PlacementManager.setLayerFilter(new LayerFilter(next, f.layer()));
			refreshLabels();
		}).bounds(cx - 155, ly, 150, 20).build());
		addRenderableWidget(Button.builder(Lang.text("placement.layer_down"), b -> layer(-1)).bounds(cx + 5, ly, 73, 20).build());
		addRenderableWidget(Button.builder(Lang.text("placement.layer_up"), b -> layer(1)).bounds(cx + 82, ly, 73, 20).build());

		int by = ly + 34;
		addRenderableWidget(Button.builder(Lang.text("placement.remove"), b -> {
			PlacementManager.remove();
			onClose();
		}).bounds(cx - 155, by, 100, 20).build());
		addRenderableWidget(Button.builder(Lang.text("placement.library"), b -> minecraft.gui.setScreen(new LibraryScreen()))
				.bounds(cx - 50, by, 100, 20).build());
		addRenderableWidget(Button.builder(Lang.text("placement.done"), b -> onClose()).bounds(cx + 55, by, 100, 20).build());
		refreshLabels();
	}

	private void refreshLabels() {
		if (visibilityButton != null)
			visibilityButton.setMessage(Lang.text(PlacementManager.isVisible() ? "placement.hide" : "placement.show"));
		if (layerModeButton != null)
			layerModeButton.setMessage(Lang.text(PlacementManager.layerFilter().mode().key));
	}

	private void nudge(int axis, int dir) {
		int n = hasShift() ? 10 * dir : dir;
		PlacementManager.move(axis == 0 ? n : 0, axis == 1 ? n : 0, axis == 2 ? n : 0);
	}

	private boolean hasShift() {
		return minecraft.hasShiftDown();
	}

	private void layer(int d) {
		Placement p = PlacementManager.placement();
		if (p == null) return;
		LayerFilter f = PlacementManager.layerFilter();
		LayerFilter.Mode mode = f.mode() == LayerFilter.Mode.ALL ? LayerFilter.Mode.SINGLE : f.mode();
		int l = Math.max(0, Math.min(p.sizeY() - 1, f.layer() + d));
		PlacementManager.setLayerFilter(new LayerFilter(mode, l));
		refreshLabels();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		// Pas de flou : on veut voir le plan bouger derrière.
		g.fill(0, 0, width, height, 0x30000000);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent instanceof LibraryScreen ? null : parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int cx = width / 2;
		int top = height / 2 - 112;
		g.fill(cx - 165, top, cx + 165, height / 2 + 92, 0xA0000000);
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, title, cx, top + 6, 0xFFFFFFFF);
		Placement p = PlacementManager.placement();
		if (p == null) {
			g.centeredText(font, Lang.str("placement.none"), cx, top + 30, 0xFFAAAAAA);
			return;
		}
		var o = p.origin();
		g.centeredText(font, Lang.str("placement.name", p.schematic.displayName()), cx, top + 18, 0xFF9FD3FF);
		g.centeredText(font, Lang.str("placement.origin", o.getX(), o.getY(), o.getZ()) + "   ·   rotation " + p.rotation() * 90
				+ "°" + (p.mirror() ? "  ·  " + Lang.str("placement.mirrored") : "") + "  ·  " + Lang.str("placement.shift"), cx, top + 30, 0xFFBBBBBB);
		LayerFilter f = PlacementManager.layerFilter();
		if (f.mode() != LayerFilter.Mode.ALL) {
			g.text(font, Lang.str("placement.layer", f.layer() + 1, p.sizeY()), cx - 155, height / 2 + 36, 0xFFFFD050, false);
		}
	}
}
