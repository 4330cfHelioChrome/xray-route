package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.Goal;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.RoutePlanner;
import io.github.heliochrome.xrayroute.core.RouteTracker;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws through walls with the vanilla gizmo renderer. Call inside a gizmo collector. */
final class Overlay {
	private static final int ROUTE_COLOR = 0xFF00FF66;
	private static final int LATER_COLOR = 0xB000C060;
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
	static void blocks(LiveGrid live, List<Scanner.Target> targets, RouteTracker route, Vec3 eye) {
		Set<Pos> onRoute = new HashSet<>(); // labelled by the route already
		route.legs().forEach(leg -> onRoute.addAll(leg.vein()));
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
			if (labelled.add(target.block()) && !onRoute.contains(p)) {
				label(target.block().getName().getString() + " " + Math.round(eye.distanceTo(center(p))) + "m", p, color, eye);
			}
		}
	}

	static void hazards(List<HazardDetector.Hazard> hazards) {
		for (HazardDetector.Hazard hazard : hazards) {
			// A flat plate on the ground; full boxes would hide what is ahead.
			Pos p = hazard.pos();
			AABB plate = new AABB(p.x(), p.y(), p.z(), p.x() + 1, p.y() + 0.05, p.z() + 1);
			Gizmos.cuboid(plate, GizmoStyle.strokeAndFill(HAZARD_STROKE, 3f, HAZARD_FILL)).setAlwaysOnTop();
		}
	}

	/** Draws the way to the next vein boldly and the rest of the route thin. */
	static void route(LiveGrid live, RouteTracker route, Vec3 eye) {
		for (int n = 0; n < route.legs().size(); n++) {
			RoutePlanner.Leg leg = route.legs().get(n);
			boolean next = n == 0;
			List<Pos> path = next ? route.pathAhead() : leg.path();
			for (int i = 1; i < path.size(); i++) {
				Gizmos.arrow(center(path.get(i - 1)), center(path.get(i)), next ? ROUTE_COLOR : LATER_COLOR, next ? 5f : 2f)
						.setAlwaysOnTop();
			}
			List<Pos> left = leg.vein().stream().filter(p -> BlockGoal.isAt(live, p, leg.goal())).toList();
			if (left.isEmpty()) {
				continue; // not loaded at the moment
			}
			if (!next) {
				// The goals of a route may be blocks that are not shown otherwise.
				GizmoStyle style = GizmoStyle.stroke(BlockGoal.color(leg.goal()));
				left.forEach(p -> Gizmos.cuboid(block(p), style).setAlwaysOnTop());
			} else {
				// No fill: the faces of a large vein add up to an opaque curtain in front of the player.
				GizmoStyle style = GizmoStyle.stroke(TARGET_COLOR, 3f);
				left.forEach(p -> Gizmos.cuboid(block(p), style).setAlwaysOnTop());
			}
			String text = next
					? describe(leg.goal(), left, eye).getString()
					: Integer.toString(n + 1);
			Pos top = left.stream().max(Comparator.comparingInt(Pos::y)).orElseThrow();
			label(text, top, TARGET_COLOR, eye);
		}
	}

	/** Name, amount, distance and height of a vein, such as "Diamond x4 12m (6 up)". */
	static Component describe(Goal goal, List<Pos> left, Vec3 eye) {
		return BlockGoal.name(goal).copy().append((left.size() > 1 ? " x" + left.size() : "") + " "
				+ Math.round(eye.distanceTo(center(left.get(0)))) + "m" + heightHint(left.get(0), eye));
	}

	/** How far above or below the player's feet the ore is, as it is hard to judge through stone. */
	private static String heightHint(Pos ore, Vec3 eye) {
		int difference = ore.y() - (int) Math.floor(eye.y - 1.5);
		return difference == 0 ? "" : difference > 0 ? " (" + difference + " up)" : " (" + -difference + " down)";
	}

	/** Text is sized in world units, so it grows with distance to stay readable. */
	private static void label(String text, Pos pos, int color, Vec3 eye) {
		float scale = (float) Math.max(0.25, eye.distanceTo(center(pos)) * 0.08);
		Gizmos.billboardTextOverBlock(text, block(pos), 0, color, scale).setAlwaysOnTop();
	}

	private static BlockPos block(Pos p) {
		return new BlockPos(p.x(), p.y(), p.z());
	}

	private static Vec3 center(Pos p) {
		return new Vec3(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5);
	}
}
