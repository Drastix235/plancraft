package fr.plancraft.schematic;

import fr.plancraft.Lang;
import fr.plancraft.PlanCraftClient;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Bibliothèque de schématiques : celles intégrées au mod (assets/plancraft/library)
 * + celles déposées par le joueur dans .minecraft/config/plancraft/schematics.
 */
public final class SchematicLibrary {
	public static final String ALL = "Toutes";
	private static final Map<String, Schematic> ENTRIES = new LinkedHashMap<>();
	private static final List<String> ERRORS = new ArrayList<>();
	private static boolean loaded;

	private SchematicLibrary() {
	}

	public static Path userFolder() {
		return FabricLoader.getInstance().getConfigDir().resolve("plancraft").resolve("schematics");
	}

	public static synchronized void ensureLoaded() {
		if (!loaded) reload();
	}

	public static synchronized void reload() {
		long t = System.nanoTime();
		ENTRIES.clear();
		ERRORS.clear();
		loaded = true;

		// 1) Bibliothèque intégrée
		ModContainer mod = FabricLoader.getInstance().getModContainer(PlanCraftClient.MOD_ID).orElseThrow();
		mod.findPath("assets/plancraft/library").ifPresent(root -> loadFolder(root, "builtin/", true));

		// 2) Dossier du joueur
		Path user = userFolder();
		try {
			Files.createDirectories(user);
		} catch (IOException ignored) {
		}
		loadFolder(user, "user/", false);

		PlanCraftClient.LOGGER.info("[PlanCraft] {} schématiques chargées en {} ms ({} erreurs)",
				ENTRIES.size(), (System.nanoTime() - t) / 1_000_000, ERRORS.size());
	}

	private static void loadFolder(Path root, String prefix, boolean builtin) {
		if (!Files.isDirectory(root)) return;
		List<Path> files;
		try (Stream<Path> s = Files.walk(root, 4)) {
			files = s.filter(Files::isRegularFile)
					.filter(p -> SchematicLoader.isSupported(p.getFileName().toString()))
					.sorted(Comparator.comparing(Path::toString))
					.toList();
		} catch (IOException e) {
			ERRORS.add(root + " : " + e.getMessage());
			return;
		}
		for (Path p : files) {
			String rel = root.relativize(p).toString().replace('\\', '/');
			String id = prefix + rel;
			try (InputStream in = Files.newInputStream(p)) {
				ENTRIES.put(id, SchematicLoader.load(id, p.getFileName().toString(), in, builtin));
			} catch (Exception e) {
				ERRORS.add(rel + " : " + e.getMessage());
				PlanCraftClient.LOGGER.warn("[PlanCraft] Impossible de lire {} : {}", rel, e.toString());
			}
		}
	}

	public static synchronized List<Schematic> all() {
		ensureLoaded();
		List<Schematic> list = new ArrayList<>(ENTRIES.values());
		list.sort(Comparator.comparing(Schematic::displayCategory).thenComparing(Schematic::displayName));
		return list;
	}

	public static synchronized Schematic get(String id) {
		ensureLoaded();
		return ENTRIES.get(id);
	}

	public static synchronized List<String> categories() {
		ensureLoaded();
		TreeSet<String> set = new TreeSet<>(Comparator.comparing((String c) -> Lang.library(c)).thenComparing(c -> c));
		for (Schematic s : ENTRIES.values()) set.add(s.category);
		List<String> list = new ArrayList<>();
		list.add(ALL);
		list.addAll(set);
		return list;
	}

	public static synchronized List<String> errors() {
		return Collections.unmodifiableList(new ArrayList<>(ERRORS));
	}
}
