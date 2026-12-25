package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.BlockGrid;
import io.github.heliochrome.xrayroute.core.Cell;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** The loaded client world. Anything not loaded counts as unbreakable. */
record LiveGrid(ClientLevel level) implements BlockGrid {
	@Override
	public byte at(int x, int y, int z) {
		BlockState state = state(x, y, z);
		return state == null ? Cell.UNBREAKABLE : Blocks.classify(level, state);
	}

	/** Null when the position is not loaded. */
	BlockState state(int x, int y, int z) {
		LevelChunkSection section = section(x, y, z);
		return section == null ? null : section.getBlockState(x & 15, y & 15, z & 15);
	}

	/** The 16x16x16 section containing the position, or null when it is not loaded. */
	LevelChunkSection section(int x, int y, int z) {
		if (y < level.getMinY() || y > level.getMaxY()) {
			return null;
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null) {
			return null;
		}
		return chunk.getSection(chunk.getSectionIndex(y));
	}
}
