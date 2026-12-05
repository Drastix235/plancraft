package fr.plancraft.gui;

import fr.plancraft.schematic.Schematic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

/** Petits aperçus 2D (vue de dessus et de face) calculés une fois à partir des couleurs de carte des blocs. */
final class Previews {
	private record Img(int w, int h, int[] argb) {
	}

	private static final Map<String, Img> TOP = new HashMap<>();
	private static final Map<String, Img> FRONT = new HashMap<>();

	private Previews() {
	}

	static void clear() {
		TOP.clear();
		FRONT.clear();
	}

	private static int color(BlockState s, float shade) {
		int c;
		try {
			MapColor mc = s.getMapColor(Minecraft.getInstance().level, BlockPos.ZERO);
			c = mc == null || mc == MapColor.NONE ? 0x9A9A9A : mc.col;
		} catch (Exception e) {
			c = 0x9A9A9A;
		}
		int r = (int) (((c >> 16) & 0xFF) * shade), g = (int) (((c >> 8) & 0xFF) * shade), b = (int) ((c & 0xFF) * shade);
		return 0xFF000000 | (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
	}

	private static Img top(Schematic s) {
		return TOP.computeIfAbsent(s.id, k -> {
			int[] px = new int[s.sizeX * s.sizeZ];
			for (int z = 0; z < s.sizeZ; z++)
				for (int x = 0; x < s.sizeX; x++) {
					for (int y = s.sizeY - 1; y >= 0; y--) {
						BlockState st = s.stateAt(x, y, z);
						if (st != null) {
							px[z * s.sizeX + x] = color(st, 0.55f + 0.45f * (y + 1) / s.sizeY);
							break;
						}
					}
				}
			return new Img(s.sizeX, s.sizeZ, px);
		});
	}

	private static Img front(Schematic s) {
		return FRONT.computeIfAbsent(s.id, k -> {
			int[] px = new int[s.sizeX * s.sizeY];
			for (int y = 0; y < s.sizeY; y++)
				for (int x = 0; x < s.sizeX; x++) {
					for (int z = s.sizeZ - 1; z >= 0; z--) { // la façade (sud) est vue en premier
						BlockState st = s.stateAt(x, y, z);
						if (st != null) {
							px[(s.sizeY - 1 - y) * s.sizeX + x] = color(st, 0.6f + 0.4f * (z + 1) / s.sizeZ);
							break;
						}
					}
				}
			return new Img(s.sizeX, s.sizeY, px);
		});
	}

	static void drawTop(GuiGraphicsExtractor g, Schematic s, int x, int y, int w, int h) {
		draw(g, top(s), x, y, w, h);
	}

	static void drawFront(GuiGraphicsExtractor g, Schematic s, int x, int y, int w, int h) {
		draw(g, front(s), x, y, w, h);
	}

	private static void draw(GuiGraphicsExtractor g, Img img, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0x60000000);
		if (img.w == 0 || img.h == 0) return;
		float scale = Math.min((float) (w - 4) / img.w, (float) (h - 4) / img.h);
		scale = Math.min(scale, 8f);
		int dw = Math.round(img.w * scale), dh = Math.round(img.h * scale);
		int ox = x + (w - dw) / 2, oy = y + (h - dh) / 2;
		// Regroupe les pixels identiques d'une ligne pour limiter le nombre de rectangles.
		for (int py = 0; py < img.h; py++) {
			int y0 = oy + Math.round(py * scale), y1 = oy + Math.round((py + 1) * scale);
			if (y1 <= y0) continue;
			int px = 0;
			while (px < img.w) {
				int c = img.argb[py * img.w + px];
				int end = px + 1;
				while (end < img.w && img.argb[py * img.w + end] == c) end++;
				if (c != 0) {
					int x0 = ox + Math.round(px * scale), x1 = ox + Math.round(end * scale);
					if (x1 > x0) g.fill(x0, y0, x1, y1, c);
				}
				px = end;
			}
		}
	}
}
