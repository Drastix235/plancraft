package fr.plancraft.gui;

import fr.plancraft.PlanCraftClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Ouvre un dossier dans l'explorateur de fichiers du système. */
final class FolderOpener {
	private FolderOpener() {
	}

	static void open(Path folder) {
		try {
			Files.createDirectories(folder);
			String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
			String path = folder.toAbsolutePath().toString();
			ProcessBuilder pb;
			if (os.contains("win")) pb = new ProcessBuilder("explorer.exe", path);
			else if (os.contains("mac")) pb = new ProcessBuilder("open", path);
			else pb = new ProcessBuilder("xdg-open", path);
			pb.start();
		} catch (Exception e) {
			PlanCraftClient.LOGGER.warn("[PlanCraft] Impossible d'ouvrir {} : {}", folder, e.toString());
		}
	}
}
