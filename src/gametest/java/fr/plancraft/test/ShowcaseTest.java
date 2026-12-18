package fr.plancraft.test;

import fr.plancraft.gui.LibraryScreen;
import fr.plancraft.gui.PlacementScreen;
import fr.plancraft.placement.LayerFilter;
import fr.plancraft.placement.Placement;
import fr.plancraft.placement.PlacementManager;
import fr.plancraft.schematic.Schematic;
import fr.plancraft.schematic.SchematicLibrary;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.concurrent.CompletableFuture;

/**
 * Scène vitrine pour les captures du README. Ne s'exécute que si PLANCRAFT_SHOWCASE=1.
 */
public class ShowcaseTest implements FabricClientGameTest {
	private static final int GROUND = -60; // premier bloc d'air d'un monde plat

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!"1".equals(System.getenv("PLANCRAFT_SHOWCASE"))) return;

		// Langue des captures : PLANCRAFT_LANG=fr_fr pour le français
		String lang = System.getenv().getOrDefault("PLANCRAFT_LANG", "en_us");
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.options.renderDistance().set(12);
			mc.options.fov().set(80);
			mc.options.bobView().set(false);
			mc.options.languageCode = lang;
			mc.getLanguageManager().setSelected(lang);
		});
		CompletableFuture<Void> reload = ctx.computeOnClient(mc -> mc.reloadResourcePacks());
		ctx.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 1200);

		try (TestSingleplayerContext sp = ctx.worldBuilder()
				.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
				.create()) {
			sp.getServer().runCommand("gamerule send_command_feedback false");
			sp.getServer().runCommand("gamerule log_admin_commands false");
			sp.getServer().runCommand("time set 6000");
			sp.getServer().runCommand("gamerule advance_time false");
			sp.getServer().runCommand("gamerule spawn_mobs false");
			sp.getServer().runCommand("weather clear 99999");
			ctx.waitTicks(40);

			// --- Village déjà construit autour du chantier
			build(sp, ctx, "Maison de village", -16, 2);
			build(sp, ctx, "Tour de guet", 18, -1);
			build(sp, ctx, "Champ de blé", -17, 15);
			build(sp, ctx, "Puits", 19, 16);
			build(sp, ctx, "Chêne géant", -4, -18);
			build(sp, ctx, "Lampadaire", 3, 14);
			build(sp, ctx, "Lampadaire", 9, 14);
			sp.getServer().runCommand("fill 4 " + (GROUND - 1) + " 10 6 " + (GROUND - 1) + " 30 minecraft:dirt_path");
			sp.getServer().runCommand("fill 4 " + (GROUND - 1) + " 30 18 " + (GROUND - 1) + " 30 minecraft:dirt_path");

			// --- Chantier en cours : chalet en pierre affiché en fantôme
			Schematic chalet = find(ctx, "Chalet en pierre");
			BlockPos origin = new BlockPos(0, GROUND - chalet.groundLevel, 0);
			ctx.runOnClient(mc -> PlacementManager.set(new Placement(chalet, origin, 0, false)));
			Placement p = ctx.computeOnClient(mc -> PlacementManager.placement());
			// Sol + bas des murs posés, avec un bloc faux et un bloc mal orienté.
			buildPartial(sp, p, (lx, ly, lz) -> ly <= 1 || (ly == 2 && lx <= 6));
			sp.getServer().runOnServer(server -> {
				ServerLevel lvl = server.overworld();
				lvl.setBlock(origin.offset(10, 2, 1), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
				lvl.setBlock(origin.offset(11, 2, 7), Blocks.DARK_OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X), 3);
			});
			sp.getServer().runCommand("give @a minecraft:stone_bricks 64");
			sp.getServer().runCommand("give @a minecraft:stone_bricks 64");
			sp.getServer().runCommand("give @a minecraft:dark_oak_stairs 40");
			sp.getServer().runCommand("give @a minecraft:dark_oak_log 6");
			sp.getServer().runCommand("give @a minecraft:glass_pane 16");
			ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
			ctx.waitTicks(160);

			// 1) Vue d'ensemble
			camera(sp, ctx, new BlockPos(14, GROUND + 8, 25), origin.offset(6, 2, 3));
			shot(ctx, "hero");

			// 2) Gros plan sur le chantier
			camera(sp, ctx, new BlockPos(11, GROUND + 4, 14), origin.offset(5, 2, 4));
			shot(ctx, "chantier");

			// 3) Couche par couche
			ctx.runOnClient(mc -> PlacementManager.setLayerFilter(new LayerFilter(LayerFilter.Mode.BELOW, 3)));
			ctx.waitTicks(10);
			shot(ctx, "couches");
			ctx.runOnClient(mc -> PlacementManager.setLayerFilter(LayerFilter.ALL));

			// 4) Réglages du plan
			camera(sp, ctx, new BlockPos(14, GROUND + 8, 25), origin.offset(6, 2, 3));
			ctx.runOnClient(mc -> mc.gui.setScreen(new PlacementScreen(null)));
			ctx.waitTicks(10);
			shot(ctx, "reglages");

			// 5) Bibliothèque, plan "Maison moderne" sélectionné
			String modernId = find(ctx, "Maison moderne").id;
			ctx.runOnClient(mc -> {
				try {
					var f = LibraryScreen.class.getDeclaredField("lastSelected");
					f.setAccessible(true);
					f.set(null, modernId);
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
				mc.gui.setScreen(new LibraryScreen());
			});
			ctx.waitTicks(10);
			shot(ctx, "bibliotheque");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));

			// 6) Plan masqué : le village tel quel
			ctx.runOnClient(mc -> PlacementManager.hide());
			ctx.waitTicks(80);
			shot(ctx, "masque");
			ctx.runOnClient(mc -> PlacementManager.show());

			// 7) Grand plan : tour de château en fantôme
			Schematic tower = find(ctx, "Tour de château");
			ctx.runOnClient(mc -> PlacementManager.set(new Placement(tower, new BlockPos(40, GROUND - tower.groundLevel, 0), 0, false)));
			Placement tp = ctx.computeOnClient(mc -> PlacementManager.placement());
			buildPartial(sp, tp, (lx, ly, lz) -> ly <= 6);
			ctx.waitTicks(60);
			camera(sp, ctx, new BlockPos(56, GROUND + 6, 22), new BlockPos(45, GROUND + 7, 5));
			shot(ctx, "tour");
		}
	}

	private interface Pos3Predicate {
		boolean test(int lx, int ly, int lz);
	}

	private static Schematic find(ClientGameTestContext ctx, String name) {
		return ctx.computeOnClient(mc -> SchematicLibrary.all().stream().filter(s -> s.name.equals(name)).findFirst().orElseThrow());
	}

	private static void build(TestSingleplayerContext sp, ClientGameTestContext ctx, String name, int x, int z) {
		Schematic s = find(ctx, name);
		Placement p = new Placement(s, new BlockPos(x, GROUND - s.groundLevel, z), 0, false);
		buildPartial(sp, p, (lx, ly, lz) -> true);
	}

	private static void buildPartial(TestSingleplayerContext sp, Placement p, Pos3Predicate filter) {
		sp.getServer().runOnServer(server -> {
			ServerLevel lvl = server.overworld();
			for (int ly = 0; ly < p.sizeY(); ly++)
				for (int lz = 0; lz < p.sizeZ(); lz++)
					for (int lx = 0; lx < p.sizeX(); lx++) {
						if (!filter.test(lx, ly, lz)) continue;
						int pi = p.paletteAt(lx, ly, lz);
						if (pi == 0) continue;
						BlockState st = p.state(pi);
						lvl.setBlock(p.origin().offset(lx, ly, lz), st, 3);
					}
		});
	}

	private static void camera(TestSingleplayerContext sp, ClientGameTestContext ctx, BlockPos eye, BlockPos target) {
		sp.getServer().runCommand("tp @a " + eye.getX() + ".5 " + eye.getY() + " " + eye.getZ() + ".5");
		ctx.waitTicks(10);
		ctx.getInput().lookAt(target);
		ctx.waitTicks(30);
	}

	private static void shot(ClientGameTestContext ctx, String name) {
		ctx.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.toastManager().clear();
		});
		ctx.waitTicks(2);
		ctx.takeScreenshot(TestScreenshotOptions.of("showcase-" + name).withSize(1920, 1080).disableCounterPrefix());
	}
}
