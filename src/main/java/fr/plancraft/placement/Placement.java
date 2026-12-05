package fr.plancraft.placement;

import fr.plancraft.schematic.Schematic;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Une schématique posée dans le monde : origine (coin min), rotation (quarts de tour horaires) et miroir.
 * Les coordonnées "locales" sont celles de la boîte transformée, alignée sur le monde : 0..sizeX()-1, etc.
 */
public final class Placement {
	public final Schematic schematic;
	private BlockPos origin;
	private int rotation; // 0..3, sens horaire vu du dessus
	private boolean mirror; // miroir est/ouest appliqué avant la rotation
	private BlockState[] palette; // palette transformée

	public Placement(Schematic schematic, BlockPos origin, int rotation, boolean mirror) {
		this.schematic = schematic;
		this.origin = origin.immutable();
		this.rotation = rotation & 3;
		this.mirror = mirror;
		rebuildPalette();
	}

	private void rebuildPalette() {
		BlockState[] src = schematic.palette;
		BlockState[] out = new BlockState[src.length];
		Rotation rot = switch (rotation) {
			case 1 -> Rotation.CLOCKWISE_90;
			case 2 -> Rotation.CLOCKWISE_180;
			case 3 -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
		for (int i = 0; i < src.length; i++) {
			BlockState s = src[i];
			if (mirror) s = s.mirror(Mirror.FRONT_BACK);
			out[i] = s.rotate(rot);
		}
		this.palette = out;
	}

	public BlockPos origin() {
		return origin;
	}

	public int rotation() {
		return rotation;
	}

	public boolean mirror() {
		return mirror;
	}

	public void setOrigin(BlockPos origin) {
		this.origin = origin.immutable();
	}

	public void setRotation(int rotation) {
		this.rotation = rotation & 3;
		rebuildPalette();
	}

	public void setMirror(boolean mirror) {
		this.mirror = mirror;
		rebuildPalette();
	}

	public int sizeX() {
		return (rotation & 1) == 0 ? schematic.sizeX : schematic.sizeZ;
	}

	public int sizeY() {
		return schematic.sizeY;
	}

	public int sizeZ() {
		return (rotation & 1) == 0 ? schematic.sizeZ : schematic.sizeX;
	}

	/** État (transformé) attendu pour un indice de palette. */
	public BlockState state(int paletteIndex) {
		return palette[paletteIndex];
	}

	/** Coordonnée X locale (boîte transformée) d'un indice de la schématique. */
	public int localX(int sx, int sz) {
		int x = mirror ? schematic.sizeX - 1 - sx : sx;
		return switch (rotation) {
			case 1 -> schematic.sizeZ - 1 - sz;
			case 2 -> schematic.sizeX - 1 - x;
			case 3 -> sz;
			default -> x;
		};
	}

	public int localZ(int sx, int sz) {
		int x = mirror ? schematic.sizeX - 1 - sx : sx;
		return switch (rotation) {
			case 1 -> x;
			case 2 -> schematic.sizeZ - 1 - sz;
			case 3 -> schematic.sizeX - 1 - x;
			default -> sz;
		};
	}

	/**
	 * Indice dans la schématique d'une position locale (boîte transformée), ou -1 si hors limites.
	 */
	public int schematicIndex(int lx, int ly, int lz) {
		if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX() || ly >= sizeY() || lz >= sizeZ()) return -1;
		int x, z;
		switch (rotation) {
			case 1 -> {
				z = schematic.sizeZ - 1 - lx;
				x = lz;
			}
			case 2 -> {
				x = schematic.sizeX - 1 - lx;
				z = schematic.sizeZ - 1 - lz;
			}
			case 3 -> {
				z = lx;
				x = schematic.sizeX - 1 - lz;
			}
			default -> {
				x = lx;
				z = lz;
			}
		}
		if (mirror) x = schematic.sizeX - 1 - x;
		return schematic.index(x, ly, z);
	}

	/** Indice de palette à une position locale, 0 si vide ou hors limites. */
	public int paletteAt(int lx, int ly, int lz) {
		int i = schematicIndex(lx, ly, lz);
		return i < 0 ? 0 : schematic.blocks[i];
	}

	public boolean contains(BlockPos pos) {
		int lx = pos.getX() - origin.getX(), ly = pos.getY() - origin.getY(), lz = pos.getZ() - origin.getZ();
		return lx >= 0 && ly >= 0 && lz >= 0 && lx < sizeX() && ly < sizeY() && lz < sizeZ();
	}
}
