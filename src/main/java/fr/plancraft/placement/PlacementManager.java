package fr.plancraft.placement;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.plancraft.PlanCraftClient;
import fr.plancraft.schematic.Schematic;
import fr.plancraft.schematic.SchematicLibrary;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** État global côté client : la schématique placée, sa visibilité, ses filtres, et la sauvegarde par monde. */
public final class PlacementManager {
	private static Placement placement;
	private static Verifier verifier;
	private static GhostRenderer renderer;
	private static boolean visible = true;
	private static LayerFilter layerFilter = LayerFilter.ALL;
	private static final Object2IntOpenHashMap<Item> inventory = new Object2IntOpenHashMap<>();
	private static int tickCounter;
	private static String worldKey;
	private static boolean saveQueued;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private PlacementManager() {
	}

	public static Placement placement() {
		return placement;
	}

	public static Verifier verifier() {
		return verifier;
	}

	public static boolean isVisible() {
		return visible && placement != null;
	}

	public static LayerFilter layerFilter() {
		return layerFilter;
	}

	public static int inventoryCount(Item item) {
		return inventory.getInt(item);
	}

	// ------------------------------------------------------------------------------------------------ actions

	public static void placeInFront(Schematic schematic) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Direction d = mc.player.getDirection();
		int rot = switch (d) {
			case SOUTH -> 2;
			case EAST -> 1;
			case WEST -> 3;
			default -> 0;
		};
		Placement p = new Placement(schematic, BlockPos.ZERO, rot, false);
		int w = p.sizeX(), depth = p.sizeZ();
		int along = d.getAxis() == Direction.Axis.X ? w : depth;
		BlockPos feet = mc.player.blockPosition();
		int dist = along / 2 + 2;
		int cx = feet.getX() + d.getStepX() * dist;
		int cz = feet.getZ() + d.getStepZ() * dist;
		p.setOrigin(new BlockPos(cx - w / 2, feet.getY() - schematic.groundLevel, cz - depth / 2));
		set(p);
		visible = true;
		message(Component.literal("Plan « " + schematic.name + " » placé devant toi").withStyle(ChatFormatting.AQUA));
	}

	public static void set(Placement p) {
		placement = p;
		layerFilter = LayerFilter.ALL;
		if (p == null) {
			verifier = null;
			renderer = null;
		} else {
			renderer = new GhostRenderer(p);
			verifier = new Verifier(p, renderer);
			renderer.setVerifier(verifier);
		}
		queueSave();
	}

	public static void remove() {
		if (placement == null) return;
		set(null);
		message(Component.literal("Plan retiré").withStyle(ChatFormatting.GRAY));
	}

	public static void show() {
		if (placement == null) {
			message(Component.literal("Aucun plan placé — ouvre la bibliothèque").withStyle(ChatFormatting.YELLOW));
			return;
		}
		visible = true;
		queueSave();
		message(Component.literal("Plan affiché").withStyle(ChatFormatting.GREEN));
	}

	public static void hide() {
		if (placement == null) return;
		visible = false;
		queueSave();
		message(Component.literal("Plan masqué").withStyle(ChatFormatting.GRAY));
	}

	public static void move(int dx, int dy, int dz) {
		if (placement == null) return;
		placement.setOrigin(placement.origin().offset(dx, dy, dz));
		transformChanged();
	}

	public static void moveTo(BlockPos pos) {
		if (placement == null) return;
		placement.setOrigin(pos);
		transformChanged();
	}

	/** Déplace le plan sur le bloc visé (ou aux pieds du joueur). */
	public static void moveToTarget() {
		Minecraft mc = Minecraft.getInstance();
		if (placement == null || mc.player == null) return;
		BlockPos target;
		if (mc.hitResult instanceof BlockHitResult bhr && mc.hitResult.getType() == HitResult.Type.BLOCK) {
			target = bhr.getBlockPos().relative(bhr.getDirection());
		} else {
			target = mc.player.blockPosition();
		}
		moveTo(target.below(placement.schematic.groundLevel));
		message(Component.literal("Plan déplacé en " + target.getX() + " " + target.getY() + " " + target.getZ()).withStyle(ChatFormatting.AQUA));
	}

	/** Déplacement relatif à la direction du regard : avant/arrière/gauche/droite. */
	public static void moveRelative(int forward, int right, int up) {
		Minecraft mc = Minecraft.getInstance();
		if (placement == null || mc.player == null) return;
		Direction f = mc.player.getDirection();
		Direction r = f.getClockWise();
		move(f.getStepX() * forward + r.getStepX() * right, up, f.getStepZ() * forward + r.getStepZ() * right);
	}

	public static void rotate() {
		if (placement == null) return;
		// Tourne autour du centre pour que le plan ne "saute" pas.
		int cx = placement.origin().getX() + placement.sizeX() / 2;
		int cz = placement.origin().getZ() + placement.sizeZ() / 2;
		placement.setRotation(placement.rotation() + 1);
		placement.setOrigin(new BlockPos(cx - placement.sizeX() / 2, placement.origin().getY(), cz - placement.sizeZ() / 2));
		renderer = new GhostRenderer(placement);
		verifier = new Verifier(placement, renderer);
		renderer.setVerifier(verifier);
		queueSave();
		message(Component.literal("Rotation : " + placement.rotation() * 90 + "°").withStyle(ChatFormatting.AQUA));
	}

	public static void toggleMirror() {
		if (placement == null) return;
		placement.setMirror(!placement.mirror());
		transformChanged();
		message(Component.literal(placement.mirror() ? "Miroir activé" : "Miroir désactivé").withStyle(ChatFormatting.AQUA));
	}

	public static void setLayerFilter(LayerFilter filter) {
		layerFilter = filter;
		if (renderer != null) renderer.markAllDirty();
	}

	private static void transformChanged() {
		if (verifier != null) verifier.reset();
		if (renderer != null) renderer.markAllDirty();
		queueSave();
	}

	private static void message(Component c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendOverlayMessage(c);
	}

	// ------------------------------------------------------------------------------------------------ boucle

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			if (worldKey != null) {
				flushSave();
				worldKey = null;
				set(null);
				saveQueued = false;
			}
			return;
		}
		String key = computeWorldKey(mc);
		if (!key.equals(worldKey)) {
			if (worldKey != null) flushSave();
			worldKey = key;
			load(key);
		}
		tickCounter++;
		if (placement != null && visible) {
			verifier.tick(mc.level, mc.player);
			if (tickCounter % 10 == 0) countInventory(mc.player.getInventory());
		}
		if (saveQueued && tickCounter % 40 == 0) flushSave();
	}

	private static void countInventory(Inventory inv) {
		inventory.clear();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty()) inventory.addTo(s.getItem(), s.getCount());
		}
	}

	public static void collectSubmits(LevelRenderContext ctx) {
		if (!isVisible() || renderer == null) return;
		CameraRenderState cam = ctx.levelState().cameraRenderState;
		Vec3 camPos = cam.pos;
		if (camPos == null) return;
		if (!renderer.prepare(camPos, cam.cullFrustum)) return;
		PoseStack ps = ctx.poseStack();
		BlockPos o = placement.origin();
		ps.pushPose();
		ps.translate(o.getX() - camPos.x, o.getY() - camPos.y, o.getZ() - camPos.z);
		GhostRenderer r = renderer;
		ctx.submitNodeCollector().submitCustomGeometry(ps, GhostRenderer.renderType(), r::emit);
		ps.popPose();
	}

	// ------------------------------------------------------------------------------------------------ sauvegarde

	private static Path storeFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("plancraft").resolve("placements.json");
	}

	private static String computeWorldKey(Minecraft mc) {
		String base;
		if (mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null) {
			base = "solo:" + mc.getSingleplayerServer().getWorldData().getLevelName();
		} else if (mc.getCurrentServer() != null) {
			base = "serveur:" + mc.getCurrentServer().ip;
		} else {
			base = "inconnu";
		}
		return base + "|" + mc.level.dimension();
	}

	private static void queueSave() {
		saveQueued = true;
	}

	private static JsonObject readStore() {
		try {
			Path f = storeFile();
			if (Files.exists(f)) return JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			PlanCraftClient.LOGGER.warn("[PlanCraft] placements.json illisible : {}", e.toString());
		}
		return new JsonObject();
	}

	private static void flushSave() {
		if (!saveQueued || worldKey == null) return;
		saveQueued = false;
		try {
			JsonObject root = readStore();
			if (placement == null) {
				root.remove(worldKey);
			} else {
				JsonObject o = new JsonObject();
				o.addProperty("schematic", placement.schematic.id);
				o.addProperty("x", placement.origin().getX());
				o.addProperty("y", placement.origin().getY());
				o.addProperty("z", placement.origin().getZ());
				o.addProperty("rotation", placement.rotation());
				o.addProperty("mirror", placement.mirror());
				o.addProperty("visible", visible);
				root.add(worldKey, o);
			}
			Path f = storeFile();
			Files.createDirectories(f.getParent());
			Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
		} catch (Exception e) {
			PlanCraftClient.LOGGER.warn("[PlanCraft] Sauvegarde impossible : {}", e.toString());
		}
	}

	private static void load(String key) {
		placement = null;
		verifier = null;
		renderer = null;
		JsonObject root = readStore();
		if (!root.has(key)) return;
		try {
			JsonObject o = root.getAsJsonObject(key);
			Schematic s = SchematicLibrary.get(o.get("schematic").getAsString());
			if (s == null) return;
			Placement p = new Placement(s, new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt()),
					o.get("rotation").getAsInt(), o.get("mirror").getAsBoolean());
			set(p);
			visible = !o.has("visible") || o.get("visible").getAsBoolean();
			saveQueued = false;
		} catch (Exception e) {
			PlanCraftClient.LOGGER.warn("[PlanCraft] Placement sauvegardé invalide : {}", e.toString());
		}
	}
}
