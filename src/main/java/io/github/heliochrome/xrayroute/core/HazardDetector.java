package io.github.heliochrome.xrayroute.core;

import java.util.ArrayList;
import java.util.List;

/** Finds drops and lava ahead of the player, including ones still hidden behind unmined blocks. */
public final class HazardDetector {
	public enum Type { DROP, LAVA }

	/** {@code pos} is the feet-level position of the dangerous column. */
	public record Hazard(Pos pos, Type type) {
	}

	private HazardDetector() {
	}

	/**
	 * @param dirX         facing direction, exactly one of dirX/dirZ is -1 or 1
	 * @param distance     how many blocks ahead to check
	 * @param dropDepth    a fall of this many blocks or more counts as a drop
	 * @param lookingDown  also check under the block the player stands on
	 */
	public static List<Hazard> find(BlockGrid grid, Pos feet, int dirX, int dirZ,
			int distance, int dropDepth, boolean lookingDown) {
		List<Hazard> hazards = new ArrayList<>();
		if (lookingDown) {
			check(grid, feet.down(), dropDepth, hazards);
		}
		for (int d = 1; d <= distance; d++) {
			for (int side = -1; side <= 1; side++) {
				Pos column = feet.add(dirX * d - dirZ * side, 0, dirZ * d + dirX * side);
				check(grid, column, dropDepth, hazards);
			}
		}
		return hazards;
	}

	private static void check(BlockGrid grid, Pos column, int dropDepth, List<Hazard> out) {
		for (int dy = 0; dy <= 2; dy++) {
			if (grid.at(column.add(0, dy, 0)) == Cell.LAVA) {
				out.add(new Hazard(column, Type.LAVA));
				return;
			}
		}
		for (int depth = 1; depth <= dropDepth; depth++) {
			byte cell = grid.at(column.add(0, -depth, 0));
			if (cell == Cell.LAVA) {
				out.add(new Hazard(column, Type.LAVA));
				return;
			}
			if (cell != Cell.AIR) {
				return;
			}
		}
		out.add(new Hazard(column, Type.DROP));
	}
}
