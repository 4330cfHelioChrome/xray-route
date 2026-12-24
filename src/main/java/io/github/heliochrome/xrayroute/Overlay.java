package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.RoutePlanner;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws through walls with the vanilla gizmo renderer. Call inside a gizmo collector. */
final class Overlay {
	private static final int ROUTE_COLOR = 0xFF00FF66;
	private static final int TARGET_COLOR = 0xFFFFFFFF;
	private static final int HAZARD_STROKE = 0xFFFF0000;
	private static final int HAZARD_FILL = 0x50FF0000;

	private Overlay() {
	}

	static void ores(LiveGrid live, List<Scanner.Found> ores) {
		for (Scanner.Found found : ores) {
			// Skip blocks that were mined since the last scan.
			if (live.at(found.pos()) == Cell.of(found.ore())) {
				Gizmos.cuboid(block(found.pos()), GizmoStyle.stroke(found.ore().color)).setAlwaysOnTop();
			}
		}
	}

	/** Outlines custom blocks and labels the nearest one of each kind with its distance. */
	static void blocks(LiveGrid live, List<Scanner.Target> targets, Vec3 eye) {
		Set<Block> labelled = new HashSet<>();
		for (Scanner.Target target : targets) {
			Pos p = target.pos();
			BlockState state = live.state(p.x(), p.y(), p.z());
			if (state == null || state.getBlock() != target.block()) {
				continue;
			}
			int color = BlockIds.color(target.block());
			Gizmos.cuboid(block(p), GizmoStyle.stroke(color)).setAlwaysOnTop();
			// Targets are sorted by distance, so the first one of a kind is the closest.
			if (labelled.add(target.block())) {
				double distance = eye.distanceTo(center(p));
				String text = target.block().getName().getString() + " " + Math.round(distance) + "m";
				// Text is sized in world units, so grow it with distance to keep it readable.
				float scale = (float) Math.max(0.25, distance * 0.08);
				Gizmos.billboardTextOverBlock(text, block(p), 0, color, scale).setAlwaysOnTop();
			}
		}
	}

	static void hazards(List<HazardDetector.Hazard> hazards) {
		for (HazardDetector.Hazard hazard : hazards) {
			Gizmos.cuboid(block(hazard.pos()), GizmoStyle.strokeAndFill(HAZARD_STROKE, 3f, HAZARD_FILL)).setAlwaysOnTop();
		}
	}

	static void route(List<RoutePlanner.Leg> legs) {
		for (int n = 0; n < legs.size(); n++) {
			RoutePlanner.Leg leg = legs.get(n);
			List<Pos> path = leg.path();
			// The next leg is drawn thicker than the later ones.
			float width = n == 0 ? 5f : 2f;
			for (int i = 1; i < path.size(); i++) {
				Gizmos.arrow(center(path.get(i - 1)), center(path.get(i)), ROUTE_COLOR, width).setAlwaysOnTop();
			}
			for (Pos ore : leg.vein()) {
				Gizmos.cuboid(block(ore), GizmoStyle.stroke(TARGET_COLOR, 3f)).setAlwaysOnTop();
			}
			Gizmos.billboardTextOverBlock(Integer.toString(n + 1), block(leg.vein().get(0)), 0, TARGET_COLOR, 1f)
					.setAlwaysOnTop();
		}
	}

	private static BlockPos block(Pos p) {
		return new BlockPos(p.x(), p.y(), p.z());
	}

	private static Vec3 center(Pos p) {
		return new Vec3(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5);
	}
}
