package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.OreType;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;

/** Turns block states into {@link Cell} values. Only used from the client thread. */
final class Blocks {
	private static final Map<BlockState, Byte> CACHE = new IdentityHashMap<>();

	private Blocks() {
	}

	static byte classify(BlockGetter level, BlockState state) {
		Byte cached = CACHE.get(state);
		if (cached == null) {
			cached = compute(level, state);
			CACHE.put(state, cached);
		}
		return cached;
	}

	private static byte compute(BlockGetter level, BlockState state) {
		if (state.isAir()) {
			return Cell.AIR;
		}
		if (state.getFluidState().is(FluidTags.LAVA)) {
			return Cell.LAVA;
		}
		OreType ore = oreOf(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
		if (ore != null) {
			return Cell.of(ore);
		}
		boolean passable = state.getCollisionShape(level, BlockPos.ZERO).isEmpty();
		if (passable) {
			return state.getFluidState().is(FluidTags.WATER) ? Cell.WATER : Cell.AIR;
		}
		if (state.getBlock().defaultDestroyTime() < 0) {
			return Cell.UNBREAKABLE;
		}
		return state.getBlock() instanceof Fallable ? Cell.FALLING : Cell.SOLID;
	}

	private static OreType oreOf(String id) {
		if (id.equals("ancient_debris")) {
			return OreType.ANCIENT_DEBRIS;
		}
		if (!id.endsWith("_ore")) {
			return null;
		}
		for (OreType type : OreType.values()) {
			String name = type.name().toLowerCase(java.util.Locale.ROOT);
			// Matches iron_ore, deepslate_iron_ore, nether_gold_ore, nether_quartz_ore.
			if (id.equals(name + "_ore") || id.endsWith("_" + name + "_ore")) {
				return type;
			}
		}
		return null;
	}
}
