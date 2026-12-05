package fr.plancraft.placement;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.plancraft.schematic.Schematic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Rendu "fantôme" de la schématique.
 * <p>
 * Optimisations :
 * <ul>
 *     <li>la schématique est découpée en sections 16x16x16 ; chaque section garde un maillage prêt à l'emploi
 *     (float[]), reconstruit uniquement quand un bloc de la section change d'état ;</li>
 *     <li>les faces cachées par un bloc plein voisin de la schématique ne sont jamais générées ;</li>
 *     <li>les blocs déjà correctement posés ne sont pas dessinés ;</li>
 *     <li>culling par frustum et par distance au niveau des sections ;</li>
 *     <li>reconstruction limitée à un budget de temps par frame (pas de saccade).</li>
 * </ul>
 */
public final class GhostRenderer {
	private static final int FLOATS_PER_VERTEX = 7; // x y z u v (bits float) couleur normale
	private static final long REBUILD_BUDGET_NANOS = 3_000_000L;
	private static final double MAX_DISTANCE = 160.0;
	private static final int[] EMPTY = new int[0];

	private final Placement placement;
	private Verifier verifier;
	private final int nx, ny, nz;
	private final int[][] meshes;
	private final boolean[] dirty;
	private final List<Integer> visible = new ArrayList<>();
	private final List<BlockStateModelPart> parts = new ArrayList<>();
	private final RandomSource random = RandomSource.create();
	private int[] scratch = new int[FLOATS_PER_VERTEX * 4 * 512];
	private int scratchLen;

	public GhostRenderer(Placement placement) {
		this.placement = placement;
		this.nx = (placement.sizeX() + 15) >> 4;
		this.ny = (placement.sizeY() + 15) >> 4;
		this.nz = (placement.sizeZ() + 15) >> 4;
		this.meshes = new int[nx * ny * nz][];
		this.dirty = new boolean[meshes.length];
		Arrays.fill(meshes, EMPTY);
		Arrays.fill(dirty, true);
	}

	public void setVerifier(Verifier verifier) {
		this.verifier = verifier;
	}

	public void markDirty(int lx, int ly, int lz) {
		int sx = lx >> 4, sy = ly >> 4, sz = lz >> 4;
		if (sx < 0 || sy < 0 || sz < 0 || sx >= nx || sy >= ny || sz >= nz) return;
		dirty[(sy * nz + sz) * nx + sx] = true;
	}

	public void markAllDirty() {
		Arrays.fill(dirty, true);
	}

	// ------------------------------------------------------------------------------------------------ rendu

	public static RenderType renderType() {
		return RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
	}

	/**
	 * Prépare la liste des sections visibles et reconstruit celles qui ont changé (budget limité).
	 * @return vrai s'il y a quelque chose à dessiner
	 */
	public boolean prepare(Vec3 cam, Frustum frustum) {
		visible.clear();
		var o = placement.origin();
		long start = System.nanoTime();
		boolean budgetLeft = true;
		// Les sections les plus proches d'abord pour la reconstruction.
		List<long[]> order = new ArrayList<>();
		for (int sy = 0; sy < ny; sy++)
			for (int sz = 0; sz < nz; sz++)
				for (int sx = 0; sx < nx; sx++) {
					double minX = o.getX() + (sx << 4), minY = o.getY() + (sy << 4), minZ = o.getZ() + (sz << 4);
					double cx = minX + 8 - cam.x, cy = minY + 8 - cam.y, cz = minZ + 8 - cam.z;
					double d2 = cx * cx + cy * cy + cz * cz;
					if (d2 > (MAX_DISTANCE + 14) * (MAX_DISTANCE + 14)) continue;
					AABB box = new AABB(minX, minY, minZ, minX + 16, minY + 16, minZ + 16);
					if (frustum != null && !frustum.isVisible(box)) continue;
					order.add(new long[]{(long) d2, (sy * nz + sz) * nx + sx});
				}
		order.sort((a, b) -> Long.compare(a[0], b[0]));
		for (long[] e : order) {
			int id = (int) e[1];
			if (dirty[id] && budgetLeft) {
				rebuild(id);
				dirty[id] = false;
				if (System.nanoTime() - start > REBUILD_BUDGET_NANOS) budgetLeft = false;
			}
			if (meshes[id].length > 0) visible.add(id);
		}
		return !visible.isEmpty();
	}

	/** Écrit les sommets des sections visibles. Appelé par le collecteur de rendu. */
	public void emit(PoseStack.Pose pose, VertexConsumer vc) {
		int light = LightCoordsUtil.FULL_BRIGHT;
		int overlay = OverlayTexture.NO_OVERLAY;
		for (int id : visible) {
			int[] m = meshes[id];
			for (int i = 0; i < m.length; i += FLOATS_PER_VERTEX) {
				int normal = m[i + 6];
				float nX = (byte) (normal) / 127f, nY = (byte) (normal >> 8) / 127f, nZ = (byte) (normal >> 16) / 127f;
				vc.addVertex(pose, Float.intBitsToFloat(m[i]), Float.intBitsToFloat(m[i + 1]), Float.intBitsToFloat(m[i + 2]))
						.setColor(m[i + 5])
						.setUv(Float.intBitsToFloat(m[i + 3]), Float.intBitsToFloat(m[i + 4]))
						.setOverlay(overlay)
						.setLight(light)
						.setNormal(pose, nX, nY, nZ);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ maillage

	private void rebuild(int id) {
		scratchLen = 0;
		Verifier v = verifier;
		if (v == null) {
			meshes[id] = EMPTY;
			return;
		}
		int sx = id % nx, sz = (id / nx) % nz, sy = id / (nx * nz);
		Minecraft mc = Minecraft.getInstance();
		BlockStateModelSet models = mc.getModelManager().getBlockStateModelSet();
		BlockColors colors = mc.getBlockColors();
		Schematic sch = placement.schematic;
		LayerFilter filter = PlacementManager.layerFilter();

		int x1 = Math.min(placement.sizeX(), (sx + 1) << 4);
		int y1 = Math.min(placement.sizeY(), (sy + 1) << 4);
		int z1 = Math.min(placement.sizeZ(), (sz + 1) << 4);
		for (int ly = sy << 4; ly < y1; ly++) {
			if (!filter.shows(ly)) continue;
			for (int lz = sz << 4; lz < z1; lz++)
				for (int lx = sx << 4; lx < x1; lx++) {
					int idx = placement.schematicIndex(lx, ly, lz);
					if (idx < 0) continue;
					int p = sch.blocks[idx];
					if (p == 0) continue;
					byte st = v.status(idx);
					if (st == Verifier.CORRECT) continue;
					BlockState state = placement.state(p);
					int tint;
					float grow;
					if (st == Verifier.WRONG_BLOCK) {
						// Cube rouge plein, visible quelle que soit la forme du bloc attendu (vitre, torche...).
						TextureAtlasSprite white = models.get(Blocks.SNOW_BLOCK.defaultBlockState()).particleMaterial().sprite();
						addCube(white, lx, ly, lz, 0x9CFF2A2A, -0.006f);
						continue;
					}
					switch (st) {
						case Verifier.WRONG_STATE -> {
							tint = 0xC0FF9A1A;
							grow = 0.004f;
						}
						default -> {
							tint = 0x80B8D8FF; // fantôme bleuté
							grow = 0f;
						}
					}
					addBlock(models, colors, state, lx, ly, lz, tint, grow, st == Verifier.MISSING || st == Verifier.UNKNOWN, filter);
				}
		}
		meshes[id] = scratchLen == 0 ? EMPTY : Arrays.copyOf(scratch, scratchLen);
	}

	private void addBlock(BlockStateModelSet models, BlockColors colors, BlockState state, int lx, int ly, int lz,
						  int tint, float grow, boolean cullAgainstNeighbours, LayerFilter filter) {
		BlockStateModel model = models.get(state);
		parts.clear();
		random.setSeed(((long) lx * 3129871L) ^ ((long) lz * 116129781L) ^ ly);
		model.collectParts(random, parts);
		int quads = 0;
		for (BlockStateModelPart part : parts) {
			for (Direction dir : Direction.values()) {
				List<BakedQuad> list = part.getQuads(dir);
				if (list.isEmpty()) continue;
				if (cullAgainstNeighbours && hidden(lx, ly, lz, dir, filter)) continue;
				for (BakedQuad q : list) {
					addQuad(q, colors, state, lx, ly, lz, tint, grow);
					quads++;
				}
			}
			for (BakedQuad q : part.getQuads(null)) {
				addQuad(q, colors, state, lx, ly, lz, tint, grow);
				quads++;
			}
		}
		if (quads == 0) {
			// Bloc sans modèle (fluide, coffre animé...) : un cube texturé avec sa particule.
			TextureAtlasSprite sprite = model.particleMaterial().sprite();
			addCube(sprite, lx, ly, lz, tint, 0.1f);
		}
	}

	/** Face cachée par un bloc plein de la schématique, affiché lui aussi (ou déjà posé). */
	private boolean hidden(int lx, int ly, int lz, Direction dir, LayerFilter filter) {
		int nxp = lx + dir.getStepX(), nyp = ly + dir.getStepY(), nzp = lz + dir.getStepZ();
		if (!filter.shows(nyp)) return false;
		int p = placement.paletteAt(nxp, nyp, nzp);
		return p != 0 && placement.state(p).isSolidRender();
	}

	private void addQuad(BakedQuad q, BlockColors colors, BlockState state, int lx, int ly, int lz, int tint, float grow) {
		int color = tint;
		BakedQuad.MaterialInfo info = q.materialInfo();
		if (info.isTinted()) {
			BlockTintSource src = colors.getTintSource(state, info.tintIndex());
			if (src != null) color = multiply(tint, src.color(state));
		}
		Vector3fc n = q.direction().getUnitVec3f();
		int packedNormal = ((int) (n.x() * 127) & 0xFF) | (((int) (n.y() * 127) & 0xFF) << 8) | (((int) (n.z() * 127) & 0xFF) << 16);
		float scale = 1f + grow * 2f;
		for (int i = 0; i < 4; i++) {
			Vector3fc pos = q.position(i);
			long uv = q.packedUV(i);
			float px = pos.x(), py = pos.y(), pz = pos.z();
			if (grow != 0f) {
				px = (px - 0.5f) * scale + 0.5f;
				py = (py - 0.5f) * scale + 0.5f;
				pz = (pz - 0.5f) * scale + 0.5f;
			}
			put(lx + px, ly + py, lz + pz, UVPair.unpackU(uv), UVPair.unpackV(uv), color, packedNormal);
		}
	}

	private void addCube(TextureAtlasSprite s, int lx, int ly, int lz, int color, float inset) {
		float a = inset, b = 1f - inset;
		float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
		float[][] faces = {
				{a, b, a, a, b, b, b, b, b, b, b, a, 0, 1, 0},       // haut
				{a, a, a, b, a, a, b, a, b, a, a, b, 0, -1, 0},      // bas
				{a, a, a, a, b, a, b, b, a, b, a, a, 0, 0, -1},      // nord
				{b, a, b, b, b, b, a, b, b, a, a, b, 0, 0, 1},       // sud
				{a, a, b, a, b, b, a, b, a, a, a, a, -1, 0, 0},      // ouest
				{b, a, a, b, b, a, b, b, b, b, a, b, 1, 0, 0}};      // est
		float[][] uvs = {{u0, v1}, {u0, v0}, {u1, v0}, {u1, v1}};
		for (float[] f : faces) {
			int packedNormal = ((int) (f[12] * 127) & 0xFF) | (((int) (f[13] * 127) & 0xFF) << 8) | (((int) (f[14] * 127) & 0xFF) << 16);
			for (int i = 0; i < 4; i++) {
				put(lx + f[i * 3], ly + f[i * 3 + 1], lz + f[i * 3 + 2], uvs[i][0], uvs[i][1], color, packedNormal);
			}
		}
	}

	private void put(float x, float y, float z, float u, float v, int color, int normal) {
		if (scratchLen + FLOATS_PER_VERTEX > scratch.length) scratch = Arrays.copyOf(scratch, scratch.length * 2);
		int[] s = scratch;
		int i = scratchLen;
		s[i] = Float.floatToRawIntBits(x);
		s[i + 1] = Float.floatToRawIntBits(y);
		s[i + 2] = Float.floatToRawIntBits(z);
		s[i + 3] = Float.floatToRawIntBits(u);
		s[i + 4] = Float.floatToRawIntBits(v);
		s[i + 5] = color;
		s[i + 6] = normal;
		scratchLen = i + FLOATS_PER_VERTEX;
	}

	private static int multiply(int argb, int rgb) {
		int a = argb >>> 24;
		int r = ((argb >> 16) & 0xFF) * ((rgb >> 16) & 0xFF) / 255;
		int g = ((argb >> 8) & 0xFF) * ((rgb >> 8) & 0xFF) / 255;
		int b = (argb & 0xFF) * (rgb & 0xFF) / 255;
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
