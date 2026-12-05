package fr.plancraft.test;

import fr.plancraft.gui.LibraryScreen;
import fr.plancraft.placement.Placement;
import fr.plancraft.placement.PlacementManager;
import fr.plancraft.schematic.Schematic;
import fr.plancraft.schematic.SchematicLibrary;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

public class PlanCraftClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("gamerule advance_time false");
			sp.getServer().runCommand("gamemode creative @a");
			ctx.waitTicks(40);

			// 1) Bibliothèque
			ctx.setScreen(LibraryScreen::new);
			ctx.waitForScreen(LibraryScreen.class);
			ctx.waitTicks(5);
			ctx.takeScreenshot("plancraft-1-bibliotheque");

			// 2) Placement d'une maison devant le joueur
			ctx.runOnClient(mc -> {
				Schematic s = SchematicLibrary.all().stream().filter(x -> x.name.equals("Maison de village")).findFirst().orElseThrow();
				mc.gui.setScreen(null);
				PlacementManager.placeInFront(s);
			});
			ctx.waitTicks(10);
			Placement p = ctx.computeOnClient(mc -> PlacementManager.placement());
			BlockPos o = p.origin();
			BlockPos center = o.offset(p.sizeX() / 2, p.sizeY() / 3, p.sizeZ() / 2);
			BlockPos eye = o.offset(p.sizeX() + 6, p.sizeY() + 4, p.sizeZ() + 9);
			sp.getServer().runCommand("tp @a " + eye.getX() + " " + eye.getY() + " " + eye.getZ());
			ctx.waitTicks(20);
			ctx.getInput().lookAt(center);
			ctx.waitTicks(30);
			ctx.takeScreenshot("plancraft-2-fantome");

			// 3) Pose une partie du plan (sol + mur correct) et un bloc faux, puis vérifie la liste.
			ctx.runOnClient(mc -> {
				var placement = PlacementManager.placement();
				StringBuilder cmds = new StringBuilder();
				for (int ly = 0; ly < 2; ly++)
					for (int lz = 0; lz < placement.sizeZ(); lz++)
						for (int lx = 0; lx < placement.sizeX(); lx++) {
							int pi = placement.paletteAt(lx, ly, lz);
							if (pi == 0) continue;
							BlockState st = placement.state(pi);
							BlockPos w = placement.origin().offset(lx, ly, lz);
							String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
							if (lx == 2 && ly == 1) id = "minecraft:gold_block"; // faux bloc exprès
							cmds.append(w.getX()).append(' ').append(w.getY()).append(' ').append(w.getZ()).append(' ').append(id).append(';');
						}
				TestState.pending = cmds.toString();
			});
			for (String c : TestState.pending.split(";")) {
				if (c.isBlank()) continue;
				String[] a = c.split(" ");
				sp.getServer().runCommand("setblock " + a[0] + " " + a[1] + " " + a[2] + " " + a[3]);
			}
			ctx.waitTicks(40);
			ctx.takeScreenshot("plancraft-3-progression");
			int correct = ctx.computeOnClient(mc -> PlacementManager.verifier().correctCount());
			System.out.println("[PlanCraft-TEST] blocs corrects = " + correct + " / " + p.schematic.blockCount);

			// 4) Masquer puis afficher
			ctx.runOnClient(mc -> PlacementManager.hide());
			ctx.waitTicks(5);
			ctx.takeScreenshot("plancraft-4-masque");
			ctx.runOnClient(mc -> PlacementManager.show());

			// 5) Écran de réglages et un plan plus grand
			ctx.runOnClient(mc -> mc.gui.setScreen(new fr.plancraft.gui.PlacementScreen(null)));
			ctx.waitTicks(5);
			ctx.takeScreenshot("plancraft-5-reglages");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));

			long t = System.nanoTime();
			ctx.runOnClient(mc -> {
				Schematic s = SchematicLibrary.all().stream().filter(x -> x.name.equals("Phare")).findFirst().orElseThrow();
				PlacementManager.placeInFront(s);
			});
			ctx.waitTicks(30);
			ctx.takeScreenshot("plancraft-6-phare");
			System.out.println("[PlanCraft-TEST] OK en " + (System.nanoTime() - t) / 1_000_000 + " ms");
		}
	}

	static final class TestState {
		static String pending = "";
	}
}
