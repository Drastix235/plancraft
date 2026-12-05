package fr.plancraft.schematic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Lecture des formats de schématiques :
 * <ul>
 *     <li>.plan — format texte (JSON) de PlanCraft, utilisé par la bibliothèque intégrée</li>
 *     <li>.nbt — fichiers de bloc de structure vanilla</li>
 *     <li>.litematic — Litematica</li>
 *     <li>.schem — Sponge (WorldEdit) v2 / v3</li>
 * </ul>
 */
public final class SchematicLoader {
	private SchematicLoader() {
	}

	public static boolean isSupported(String fileName) {
		String f = fileName.toLowerCase(Locale.ROOT);
		return f.endsWith(".plan") || f.endsWith(".nbt") || f.endsWith(".litematic") || f.endsWith(".schem");
	}

	public static Schematic load(String id, String fileName, InputStream in, boolean builtin) throws IOException {
		String f = fileName.toLowerCase(Locale.ROOT);
		String baseName = fileName.replaceAll("\\.[^.]+$", "").replace('_', ' ');
		if (f.endsWith(".plan")) {
			return loadPlan(id, new String(in.readAllBytes(), StandardCharsets.UTF_8), builtin);
		}
		CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.create(256L * 1024 * 1024));
		if (f.endsWith(".litematic")) return loadLitematic(id, baseName, root);
		if (f.endsWith(".schem")) return loadSponge(id, baseName, root);
		return loadStructure(id, baseName, root);
	}

	// ------------------------------------------------------------------ .plan

	public static BlockState parseState(String s) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, s, false).blockState();
		} catch (CommandSyntaxException e) {
			throw new IllegalArgumentException("Bloc invalide '" + s + "' : " + e.getMessage());
		}
	}

	private static Schematic loadPlan(String id, String json, boolean builtin) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		String name = str(o, "name", id);
		Map<Character, BlockState> palette = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("palette").entrySet()) {
			if (e.getKey().length() != 1) throw new IllegalArgumentException("Clé de palette invalide : " + e.getKey());
			palette.put(e.getKey().charAt(0), parseState(e.getValue().getAsString()));
		}
		JsonArray layers = o.getAsJsonArray("layers");
		int sy = layers.size(), sz = 0, sx = 0;
		for (JsonElement layer : layers) {
			JsonArray rows = layer.getAsJsonArray();
			sz = Math.max(sz, rows.size());
			for (JsonElement r : rows) sx = Math.max(sx, r.getAsString().length());
		}
		SchematicBuilder b = new SchematicBuilder(sx, sy, sz);
		for (int y = 0; y < sy; y++) {
			JsonArray rows = layers.get(y).getAsJsonArray();
			for (int z = 0; z < rows.size(); z++) {
				String row = rows.get(z).getAsString();
				for (int x = 0; x < row.length(); x++) {
					char c = row.charAt(x);
					if (c == '.' || c == ' ') continue;
					BlockState st = palette.get(c);
					if (st == null) throw new IllegalArgumentException("Caractère '" + c + "' absent de la palette (" + name + ")");
					b.set(x, y, z, st);
				}
			}
		}
		return b.build(id, name, str(o, "category", "Divers"), str(o, "description", ""), str(o, "author", "PlanCraft"),
				builtin, o.has("groundLevel") ? o.get("groundLevel").getAsInt() : 0);
	}

	private static String str(JsonObject o, String key, String def) {
		return o.has(key) ? o.get(key).getAsString() : def;
	}

	// ------------------------------------------------------------------ .nbt (structure vanilla)

	private static BlockState readState(CompoundTag tag) {
		try {
			return NbtUtils.readBlockState(BuiltInRegistries.BLOCK, tag);
		} catch (Exception e) {
			return Blocks.AIR.defaultBlockState();
		}
	}

	private static Schematic loadStructure(String id, String name, CompoundTag root) {
		ListTag size = root.getListOrEmpty("size");
		int sx = size.getIntOr(0, 0), sy = size.getIntOr(1, 0), sz = size.getIntOr(2, 0);
		ListTag paletteTag = root.getListOrEmpty("palette");
		if (paletteTag.isEmpty()) {
			ListTag palettes = root.getListOrEmpty("palettes");
			if (!palettes.isEmpty()) paletteTag = palettes.getListOrEmpty(0);
		}
		BlockState[] pal = new BlockState[paletteTag.size()];
		for (int i = 0; i < pal.length; i++) pal[i] = readState(paletteTag.getCompoundOrEmpty(i));
		SchematicBuilder b = new SchematicBuilder(sx, sy, sz);
		ListTag blocks = root.getListOrEmpty("blocks");
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag bt = blocks.getCompoundOrEmpty(i);
			ListTag pos = bt.getListOrEmpty("pos");
			int s = bt.getIntOr("state", -1);
			if (s < 0 || s >= pal.length) continue;
			b.set(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0), pal[s]);
		}
		return b.build(id, name, "Mes schématiques", "Structure vanilla (.nbt)", root.getStringOr("author", "?"), false, 0);
	}

	// ------------------------------------------------------------------ .litematic

	private static Schematic loadLitematic(String id, String fallbackName, CompoundTag root) {
		CompoundTag meta = root.getCompoundOrEmpty("Metadata");
		CompoundTag regions = root.getCompoundOrEmpty("Regions");
		// 1) boîte englobante de toutes les régions
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (String key : regions.keySet()) {
			CompoundTag r = regions.getCompoundOrEmpty(key);
			int[] box = litematicRegionBox(r);
			minX = Math.min(minX, box[0]);
			minY = Math.min(minY, box[1]);
			minZ = Math.min(minZ, box[2]);
			maxX = Math.max(maxX, box[0] + box[3] - 1);
			maxY = Math.max(maxY, box[1] + box[4] - 1);
			maxZ = Math.max(maxZ, box[2] + box[5] - 1);
		}
		if (minX == Integer.MAX_VALUE) throw new IllegalArgumentException("Aucune région dans le fichier");
		SchematicBuilder b = new SchematicBuilder(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
		// 2) blocs
		for (String key : regions.keySet()) {
			CompoundTag r = regions.getCompoundOrEmpty(key);
			int[] box = litematicRegionBox(r);
			ListTag palTag = r.getListOrEmpty("BlockStatePalette");
			BlockState[] pal = new BlockState[palTag.size()];
			for (int i = 0; i < pal.length; i++) pal[i] = readState(palTag.getCompoundOrEmpty(i));
			long[] data = r.getLongArray("BlockStates").orElse(new long[0]);
			int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, pal.length - 1)));
			long mask = (1L << bits) - 1L;
			int w = box[3], h = box[4], l = box[5];
			long volume = (long) w * h * l;
			for (long i = 0; i < volume; i++) {
				long startOffset = i * bits;
				int startIdx = (int) (startOffset >> 6);
				int endIdx = (int) (((i + 1) * bits - 1) >> 6);
				if (endIdx >= data.length) break;
				int startBit = (int) (startOffset & 63);
				int v;
				if (startIdx == endIdx) v = (int) ((data[startIdx] >>> startBit) & mask);
				else v = (int) (((data[startIdx] >>> startBit) | (data[endIdx] << (64 - startBit))) & mask);
				if (v <= 0 || v >= pal.length) continue;
				int x = (int) (i % w), z = (int) ((i / w) % l), y = (int) (i / ((long) w * l));
				b.set(box[0] + x - minX, box[1] + y - minY, box[2] + z - minZ, pal[v]);
			}
		}
		return b.build(id, meta.getStringOr("Name", fallbackName), "Mes schématiques",
				meta.getStringOr("Description", "Schématique Litematica"), meta.getStringOr("Author", "?"), false, 0);
	}

	/** {minX, minY, minZ, sizeX, sizeY, sizeZ} d'une région Litematica (tailles éventuellement négatives). */
	private static int[] litematicRegionBox(CompoundTag r) {
		CompoundTag pos = r.getCompoundOrEmpty("Position");
		CompoundTag size = r.getCompoundOrEmpty("Size");
		int px = pos.getIntOr("x", 0), py = pos.getIntOr("y", 0), pz = pos.getIntOr("z", 0);
		int sx = size.getIntOr("x", 1), sy = size.getIntOr("y", 1), sz = size.getIntOr("z", 1);
		return new int[]{
				sx < 0 ? px + sx + 1 : px, sy < 0 ? py + sy + 1 : py, sz < 0 ? pz + sz + 1 : pz,
				Math.abs(sx), Math.abs(sy), Math.abs(sz)};
	}

	// ------------------------------------------------------------------ .schem (Sponge v2/v3)

	private static Schematic loadSponge(String id, String name, CompoundTag root) {
		CompoundTag s = root.contains("Schematic") ? root.getCompoundOrEmpty("Schematic") : root;
		int w = s.getIntOr("Width", 0), h = s.getIntOr("Height", 0), l = s.getIntOr("Length", 0);
		CompoundTag paletteTag;
		byte[] data;
		if (s.contains("Blocks")) { // v3
			CompoundTag blocks = s.getCompoundOrEmpty("Blocks");
			paletteTag = blocks.getCompoundOrEmpty("Palette");
			data = blocks.getByteArray("Data").orElse(new byte[0]);
		} else { // v2
			paletteTag = s.getCompoundOrEmpty("Palette");
			data = s.getByteArray("BlockData").orElse(new byte[0]);
		}
		Map<Integer, BlockState> pal = new HashMap<>();
		for (String key : paletteTag.keySet()) {
			BlockState st;
			try {
				st = parseState(key);
			} catch (Exception e) {
				st = Blocks.AIR.defaultBlockState();
			}
			pal.put(paletteTag.getIntOr(key, -1), st);
		}
		SchematicBuilder b = new SchematicBuilder(w, h, l);
		int i = 0, p = 0;
		while (p < data.length) {
			int value = 0, shift = 0;
			byte cur;
			do {
				cur = data[p++];
				value |= (cur & 0x7F) << shift;
				shift += 7;
			} while ((cur & 0x80) != 0 && p < data.length);
			BlockState st = pal.get(value);
			if (st != null) {
				int x = i % w, z = (i / w) % l, y = i / (w * l);
				b.set(x, y, z, st);
			}
			i++;
		}
		CompoundTag meta = s.getCompoundOrEmpty("Metadata");
		return b.build(id, meta.getStringOr("Name", name), "Mes schématiques", "Schématique WorldEdit (.schem)",
				meta.getStringOr("Author", "?"), false, 0);
	}
}
