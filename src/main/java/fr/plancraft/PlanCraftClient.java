package fr.plancraft;

import com.mojang.blaze3d.platform.InputConstants;
import fr.plancraft.gui.LibraryScreen;
import fr.plancraft.gui.PlacementScreen;
import fr.plancraft.hud.MaterialHud;
import fr.plancraft.placement.PlacementManager;
import fr.plancraft.schematic.SchematicLibrary;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PlanCraftClient implements ClientModInitializer {
	public static final String MOD_ID = "plancraft";
	public static final Logger LOGGER = LoggerFactory.getLogger("PlanCraft");

	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

	private static KeyMapping openLibrary, show, hide, settings, moveHere, rotate, mirror;
	private static KeyMapping forward, back, left, right, up, down;

	@Override
	public void onInitializeClient() {
		openLibrary = key("open_library", InputConstants.KEY_B);
		show = key("show", InputConstants.KEY_V);
		hide = key("hide", InputConstants.KEY_N);
		settings = key("settings", InputConstants.KEY_K);
		moveHere = key("move_here", InputConstants.KEY_G);
		rotate = key("rotate", InputConstants.KEY_R);
		mirror = key("mirror", InputConstants.UNKNOWN.getValue());
		forward = key("move_forward", InputConstants.KEY_UP);
		back = key("move_back", InputConstants.KEY_DOWN);
		left = key("move_left", InputConstants.KEY_LEFT);
		right = key("move_right", InputConstants.KEY_RIGHT);
		up = key("move_up", InputConstants.KEY_PAGEUP);
		down = key("move_down", InputConstants.KEY_PAGEDOWN);

		ClientLifecycleEvents.CLIENT_STARTED.register(client -> SchematicLibrary.ensureLoaded());
		ClientTickEvents.END_CLIENT_TICK.register(PlanCraftClient::onTick);
		LevelRenderEvents.COLLECT_SUBMITS.register(PlacementManager::collectSubmits);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "materials"), MaterialHud::extract);
	}

	private static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.plancraft." + name, InputConstants.Type.KEYBOARD, code, CATEGORY));
	}

	private static void onTick(Minecraft mc) {
		while (openLibrary.consumeClick()) mc.gui.setScreen(new LibraryScreen());
		while (settings.consumeClick()) mc.gui.setScreen(new PlacementScreen(null));
		while (show.consumeClick()) PlacementManager.show();
		while (hide.consumeClick()) PlacementManager.hide();

		boolean active = PlacementManager.isVisible();
		while (moveHere.consumeClick()) if (active) PlacementManager.moveToTarget();
		while (rotate.consumeClick()) if (active) PlacementManager.rotate();
		while (mirror.consumeClick()) if (active) PlacementManager.toggleMirror();
		while (forward.consumeClick()) if (active) PlacementManager.moveRelative(1, 0, 0);
		while (back.consumeClick()) if (active) PlacementManager.moveRelative(-1, 0, 0);
		while (left.consumeClick()) if (active) PlacementManager.moveRelative(0, -1, 0);
		while (right.consumeClick()) if (active) PlacementManager.moveRelative(0, 1, 0);
		while (up.consumeClick()) if (active) PlacementManager.moveRelative(0, 0, 1);
		while (down.consumeClick()) if (active) PlacementManager.moveRelative(0, 0, -1);

		PlacementManager.tick(mc);
	}
}
