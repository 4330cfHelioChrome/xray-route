package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.BlockGrid;
import io.github.heliochrome.xrayroute.core.Cell;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** The loaded client world. Anything not loaded counts as unbreakable. */
record LiveGrid(ClientLevel level) implements BlockGrid {
	@Override
	public byte at(int x, int y, int z) {
		if (y < level.getMinY() || y > level.getMaxY()) {
			return Cell.UNBREAKABLE;
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null) {
			return Cell.UNBREAKABLE;
		}
		LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
		return Blocks.classify(level, section.getBlockState(x & 15, y & 15, z & 15));
	}
}
