package fr.plancraft;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Textes du mod en français et en anglais.
 * Interface : fichiers lang/*.json. Plans intégrés : en français dans les .plan, traduits par library_en.json
 * (texte français -> texte anglais ; un texte absent reste en français).
 */
public final class Lang {
	private static Map<String, String> library;

	private Lang() {
	}

	public static MutableComponent text(String key, Object... args) {
		return Component.translatable("plancraft." + key, args);
	}

	public static String str(String key, Object... args) {
		return text(key, args).getString();
	}

	/** Nom, catégorie ou description d'un plan intégré, dans la langue du jeu. */
	public static String library(String french) {
		if (Minecraft.getInstance().getLanguageManager().getSelected().startsWith("fr")) return french;
		return table().getOrDefault(french, french);
	}

	private static synchronized Map<String, String> table() {
		if (library == null) {
			library = new HashMap<>();
			try (InputStream in = Lang.class.getResourceAsStream("/assets/plancraft/library_en.json")) {
				for (Map.Entry<String, JsonElement> e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
						.getAsJsonObject().entrySet()) library.put(e.getKey(), e.getValue().getAsString());
			} catch (Exception e) {
				PlanCraftClient.LOGGER.warn("[PlanCraft] library_en.json: {}", e.toString());
			}
		}
		return library;
	}
}
