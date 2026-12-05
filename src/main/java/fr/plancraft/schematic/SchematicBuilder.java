package fr.plancraft.schematic;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Assemble une {@link Schematic} bloc par bloc en construisant la palette au passage. */
public final class SchematicBuilder {
	private final int sx, sy, sz;
	private final short[] blocks;
	private final List<BlockState> palette = new ArrayList<>();
	private final Object2IntOpenHashMap<BlockState> lookup = new Object2IntOpenHashMap<>();

	public SchematicBuilder(int sx, int sy, int sz) {
		if (sx <= 0 || sy <= 0 || sz <= 0) throw new IllegalArgumentException("Taille invalide " + sx + "x" + sy + "x" + sz);
		if ((long) sx * sy * sz > 16_000_000L) throw new IllegalArgumentException("Schématique trop grande (" + sx + "x" + sy + "x" + sz + ")");
		this.sx = sx;
		this.sy = sy;
		this.sz = sz;
		this.blocks = new short[sx * sy * sz];
		palette.add(Blocks.AIR.defaultBlockState()); // index 0 = vide
		lookup.defaultReturnValue(-1);
	}

	public void set(int x, int y, int z, BlockState state) {
		if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return;
		short idx = 0;
		if (state != null && !state.isAir() && !state.is(Blocks.STRUCTURE_VOID)) {
			int p = lookup.getInt(state);
			if (p < 0) {
				if (palette.size() >= Short.MAX_VALUE) throw new IllegalStateException("Palette trop grande");
				p = palette.size();
				palette.add(state);
				lookup.put(state, p);
			}
			idx = (short) p;
		}
		blocks[(y * sz + z) * sx + x] = idx;
	}

	public Schematic build(String id, String name, String category, String description, String author, boolean builtin, int groundLevel) {
		return new Schematic(id, name, category, description, author, builtin, sx, sy, sz, groundLevel,
				palette.toArray(new BlockState[0]), blocks);
	}
}
