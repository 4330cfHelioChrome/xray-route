package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.Snapshot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Copies the area around the player a slice per tick, so large radii do not freeze the game. */
final class Scanner {
	record Found(Pos pos, OreType ore) {
	}

	record Target(Pos pos, Block block) {
	}

	/** The lists hold the nearest blocks only; the counts include every ore found. */
	record Result(Snapshot snapshot, List<Found> ores, List<Target> blocks, Map<OreType, Integer> counts) {
	}

	private static final int CELLS_PER_TICK = 100_000;
	private static final int MAX_HIGHLIGHTS = 512;

	private Snapshot pending;
	/** Next cell to copy, always the start of a row along x. */
	private int cursor;
	private Set<OreType> wantedOres = Set.of();
	private Set<Block> wantedBlocks = Set.of();
	private Set<OreType> goalOres = Set.of();
	private Map<Block, BlockGoal> goalBlocks = Map.of();
	private List<Found> ores = new ArrayList<>();
	private List<Target> targets = new ArrayList<>();

	void reset() {
		pending = null;
	}

	boolean isRunning() {
		return pending != null;
	}

	/** The first two sets are listed in the result; the other two are marked in the snapshot for the route. */
	void start(Pos center, int radius, Set<OreType> oreTypes, Set<Block> blocks, Set<OreType> routeOres,
			Set<Block> routeBlocks) {
		goalOres = Set.copyOf(routeOres);
		goalBlocks = new HashMap<>();
		routeBlocks.forEach(block -> goalBlocks.put(block, new BlockGoal(block)));
		wantedOres = Set.copyOf(oreTypes);
		wantedBlocks = blocks;
		ores = new ArrayList<>();
		targets = new ArrayList<>();
		pending = new Snapshot(center, radius);
		cursor = 0;
	}

	/** Returns the result on the tick the scan finishes, otherwise null. */
	Result tick(ClientLevel level) {
		if (pending == null) {
			return null;
		}
		LiveGrid live = new LiveGrid(level);
		int end = Math.min(cursor + CELLS_PER_TICK, pending.volume());
		while (cursor < end) {
			copyRow(live, cursor);
			cursor += pending.size;
		}
		if (cursor < pending.volume()) {
			return null;
		}
		Snapshot done = pending;
		pending = null;
		ores.sort(Comparator.comparingLong(f -> distanceSquared(f.pos(), done.center)));
		targets.sort(Comparator.comparingLong(t -> distanceSquared(t.pos(), done.center)));
		Map<OreType, Integer> counts = new EnumMap<>(OreType.class);
		ores.forEach(found -> counts.merge(found.ore(), 1, Integer::sum));
		return new Result(done, nearest(ores), nearest(targets), counts);
	}

	/** Copies one row along x, looking each chunk section up only once. */
	private void copyRow(LiveGrid live, int start) {
		Pos first = pending.position(start);
		LevelChunkSection section = null;
		boolean empty = false;
		for (int i = 0; i < pending.size; i++) {
			int x = first.x() + i;
			if (i == 0 || (x & 15) == 0) {
				section = live.section(x, first.y(), first.z());
				empty = section != null && section.hasOnlyAir();
			}
			if (empty) {
				continue; // new snapshots are filled with air
			}
			if (section == null) {
				pending.set(start + i, Cell.UNBREAKABLE);
				continue;
			}
			BlockState state = section.getBlockState(x & 15, first.y() & 15, first.z() & 15);
			byte cell = Blocks.classify(live.level(), state);
			pending.set(start + i, cell);
			if (Cell.isOre(cell) && wantedOres.contains(Cell.oreOf(cell))) {
				ores.add(new Found(first.add(i, 0, 0), Cell.oreOf(cell)));
			}
			if (Cell.isOre(cell) && goalOres.contains(Cell.oreOf(cell))) {
				pending.setGoal(start + i, Cell.oreOf(cell));
			} else if (!goalBlocks.isEmpty() && !(state.getBlock() instanceof LiquidBlock)) {
				BlockGoal goal = goalBlocks.get(state.getBlock());
				if (goal != null) {
					pending.setGoal(start + i, goal);
				}
			}
			if (wantedBlocks.contains(state.getBlock())) {
				targets.add(new Target(first.add(i, 0, 0), state.getBlock()));
			}
		}
	}

	private static <T> List<T> nearest(List<T> sorted) {
		return sorted.size() > MAX_HIGHLIGHTS ? new ArrayList<>(sorted.subList(0, MAX_HIGHLIGHTS)) : sorted;
	}

	private static long distanceSquared(Pos a, Pos b) {
		long dx = a.x() - b.x();
		long dy = a.y() - b.y();
		long dz = a.z() - b.z();
		return dx * dx + dy * dy + dz * dz;
	}
}
