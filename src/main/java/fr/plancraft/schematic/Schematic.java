package fr.plancraft.schematic;

import fr.plancraft.Lang;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;

/**
 * Schématique compacte : une palette d'états de blocs + un tableau d'indices (short).
 * L'index 0 de la palette est toujours "vide" (rien à poser).
 * Ordre de stockage : index = (y * sizeZ + z) * sizeX + x
 */
public final class Schematic {
	public final String id;
	public final String name;
	public final String category;
	public final String description;
	public final String author;
	public final boolean builtin;
	public final int sizeX, sizeY, sizeZ;
	/** Couche (Y local) qui doit se trouver au niveau des pieds du joueur au placement. */
	public final int groundLevel;
	public final BlockState[] palette;
	public final short[] blocks;
	/** Nombre de blocs non vides. */
	public final int blockCount;
	/** Indices (dans blocks) des positions non vides, triés : sert à itérer vite. */
	public final int[] solidIndices;
	/** Item nécessaire (et quantité) pour chaque entrée de la palette. */
	public final Item[] paletteItem;
	public final int[] paletteItemCount;
	/** Liste totale des matériaux (item -> quantité), triée par quantité décroissante. */
	public final Object2IntLinkedOpenHashMap<Item> materials;

	public Schematic(String id, String name, String category, String description, String author, boolean builtin,
					 int sizeX, int sizeY, int sizeZ, int groundLevel, BlockState[] palette, short[] blocks) {
		this.id = id;
		this.name = name;
		this.category = category;
		this.description = description;
		this.author = author;
		this.builtin = builtin;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.groundLevel = groundLevel;
		this.palette = palette;
		this.blocks = blocks;

		this.paletteItem = new Item[palette.length];
		this.paletteItemCount = new int[palette.length];
		for (int i = 1; i < palette.length; i++) {
			computeItem(i, palette[i]);
		}

		int count = 0;
		for (short b : blocks) if (b != 0) count++;
		this.blockCount = count;
		this.solidIndices = new int[count];
		int[] perPalette = new int[palette.length];
		int k = 0;
		for (int i = 0; i < blocks.length; i++) {
			if (blocks[i] != 0) {
				solidIndices[k++] = i;
				perPalette[blocks[i]]++;
			}
		}

		Object2IntLinkedOpenHashMap<Item> raw = new Object2IntLinkedOpenHashMap<>();
		for (int i = 1; i < palette.length; i++) {
			if (paletteItem[i] != Items.AIR && perPalette[i] > 0) {
				raw.addTo(paletteItem[i], perPalette[i] * paletteItemCount[i]);
			}
		}
		this.materials = new Object2IntLinkedOpenHashMap<>();
		raw.object2IntEntrySet().stream()
				.sorted((a, b) -> Integer.compare(b.getIntValue(), a.getIntValue()))
				.forEach(e -> materials.put(e.getKey(), e.getIntValue()));
	}

	private void computeItem(int i, BlockState state) {
		Block block = state.getBlock();
		Item item = block.asItem();
		int n = 1;
		// Les blocs en deux parties ne se comptent qu'une fois.
		if (block instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) n = 0;
		else if (block instanceof DoublePlantBlock && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) n = 0;
		else if (block instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD) n = 0;
		else if (block instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE) n = 2;
		if (item == Items.AIR) {
			// Fluides : un seau.
			if (state.getFluidState().is(Fluids.WATER)) item = Items.WATER_BUCKET;
			else if (state.getFluidState().is(Fluids.LAVA)) item = Items.LAVA_BUCKET;
		}
		paletteItem[i] = n == 0 ? Items.AIR : item;
		paletteItemCount[i] = n;
	}

	public String displayName() {
		return builtin ? Lang.library(name) : name;
	}

	public String displayCategory() {
		return Lang.library(category);
	}

	public String displayDescription() {
		return Lang.library(description);
	}

	/** Texte parcouru par la recherche : le français et la langue affichée. */
	public String searchText() {
		return String.join("\n", name, category, description, displayName(), displayCategory(), displayDescription())
				.toLowerCase(java.util.Locale.ROOT);
	}

	public int index(int x, int y, int z) {
		return (y * sizeZ + z) * sizeX + x;
	}

	public int xOf(int index) {
		return index % sizeX;
	}

	public int zOf(int index) {
		return (index / sizeX) % sizeZ;
	}

	public int yOf(int index) {
		return index / (sizeX * sizeZ);
	}

	public BlockState stateAt(int x, int y, int z) {
		if (x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ) return null;
		short p = blocks[index(x, y, z)];
		return p == 0 ? null : palette[p];
	}

	public int totalItems() {
		int t = 0;
		for (Object2IntMap.Entry<Item> e : materials.object2IntEntrySet()) t += e.getIntValue();
		return t;
	}
}
