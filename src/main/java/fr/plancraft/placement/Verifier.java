package fr.plancraft.placement;

import fr.plancraft.schematic.Schematic;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Set;

/**
 * Compare progressivement la schématique au monde (quelques milliers de blocs par tick, en priorité autour du joueur).
 * Maintient les compteurs de matériaux posés de manière incrémentale : aucun recalcul complet par frame.
 */
public final class Verifier {
	public static final byte UNKNOWN = 0;     // chunk non chargé / pas encore vérifié
	public static final byte MISSING = 1;     // à poser
	public static final byte WRONG_BLOCK = 2; // un autre bloc occupe la place
	public static final byte WRONG_STATE = 3; // bon bloc, mauvaise orientation
	public static final byte CORRECT = 4;

	/** Propriétés qui comptent vraiment (les autres — connexions, eau, alimentation... — se recalculent en jeu). */
	private static final Set<String> IMPORTANT = Set.of("facing", "axis", "half", "type", "rotation", "hinge", "face",
			"part", "orientation", "attachment", "mode", "layers", "delay");

	private static final int BUDGET_PER_TICK = 20_000;
	private static final int NEAR_RADIUS = 7;

	private final Placement placement;
	private final Schematic schematic;
	private final byte[] status;
	private final Object2IntOpenHashMap<Item> placed = new Object2IntOpenHashMap<>();
	private final GhostRenderer renderer;
	private int cursor;
	private int correctCount;
	private int checkedOnce;
	private boolean firstPassDone;
	private final BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

	public Verifier(Placement placement, GhostRenderer renderer) {
		this.placement = placement;
		this.schematic = placement.schematic;
		this.status = new byte[schematic.blocks.length];
		this.renderer = renderer;
	}

	public byte status(int schematicIndex) {
		return status[schematicIndex];
	}

	public int correctCount() {
		return correctCount;
	}

	public int placedOf(Item item) {
		return placed.getInt(item);
	}

	public boolean firstPassDone() {
		return firstPassDone;
	}

	/** Remet tout à zéro (déplacement, rotation...). */
	public void reset() {
		java.util.Arrays.fill(status, UNKNOWN);
		placed.clear();
		correctCount = 0;
		cursor = 0;
		checkedOnce = 0;
		firstPassDone = false;
	}

	public void tick(ClientLevel level, Player player) {
		int[] solid = schematic.solidIndices;
		if (solid.length == 0) {
			firstPassDone = true;
			return;
		}
		// 1) Zone autour du joueur : retour instantané quand on pose/casse un bloc.
		BlockPos o = placement.origin();
		BlockPos pp = player.blockPosition();
		int x0 = Math.max(0, pp.getX() - NEAR_RADIUS - o.getX()), x1 = Math.min(placement.sizeX() - 1, pp.getX() + NEAR_RADIUS - o.getX());
		int y0 = Math.max(0, pp.getY() - NEAR_RADIUS - o.getY()), y1 = Math.min(placement.sizeY() - 1, pp.getY() + NEAR_RADIUS + 2 - o.getY());
		int z0 = Math.max(0, pp.getZ() - NEAR_RADIUS - o.getZ()), z1 = Math.min(placement.sizeZ() - 1, pp.getZ() + NEAR_RADIUS - o.getZ());
		for (int ly = y0; ly <= y1; ly++)
			for (int lz = z0; lz <= z1; lz++)
				for (int lx = x0; lx <= x1; lx++) {
					int idx = placement.schematicIndex(lx, ly, lz);
					if (idx >= 0 && schematic.blocks[idx] != 0) check(level, idx, lx, ly, lz);
				}

		// 2) Balayage progressif de tout le reste.
		int budget = Math.min(BUDGET_PER_TICK, solid.length);
		for (int n = 0; n < budget; n++) {
			if (cursor >= solid.length) {
				cursor = 0;
				firstPassDone = true;
			}
			int idx = solid[cursor++];
			int sx = schematic.xOf(idx), sy = schematic.yOf(idx), sz = schematic.zOf(idx);
			check(level, idx, placement.localX(sx, sz), sy, placement.localZ(sx, sz));
		}
		if (!firstPassDone && checkedOnce >= solid.length) firstPassDone = true;
	}

	private void check(ClientLevel level, int idx, int lx, int ly, int lz) {
		BlockPos o = placement.origin();
		mpos.set(o.getX() + lx, o.getY() + ly, o.getZ() + lz);
		byte s;
		if (!level.hasChunk(mpos.getX() >> 4, mpos.getZ() >> 4)) {
			s = UNKNOWN;
		} else {
			int p = schematic.blocks[idx];
			BlockState expected = placement.state(p);
			BlockState actual = level.getBlockState(mpos);
			if (actual == expected) s = CORRECT;
			else if (actual.getBlock() == expected.getBlock()) s = sameImportantProps(expected, actual) ? CORRECT : WRONG_STATE;
			else if (actual.isAir() || (actual.canBeReplaced() && !expected.canBeReplaced())) s = MISSING;
			else s = WRONG_BLOCK;
		}
		byte old = status[idx];
		if (old == s) return;
		if (old == UNKNOWN) checkedOnce++;
		status[idx] = s;

		int p = schematic.blocks[idx];
		Item item = schematic.paletteItem[p];
		int n = schematic.paletteItemCount[p];
		boolean wasPlaced = old == CORRECT || old == WRONG_STATE;
		boolean isPlaced = s == CORRECT || s == WRONG_STATE;
		if (wasPlaced != isPlaced && n > 0) placed.addTo(item, isPlaced ? n : -n);
		if (old == CORRECT) correctCount--;
		if (s == CORRECT) correctCount++;
		renderer.markDirty(lx, ly, lz);
	}

	private static boolean sameImportantProps(BlockState a, BlockState b) {
		for (Property<?> prop : a.getProperties()) {
			if (IMPORTANT.contains(prop.getName()) && !a.getValue(prop).equals(b.getValue(prop))) return false;
		}
		return true;
	}
}
