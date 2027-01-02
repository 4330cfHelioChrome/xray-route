package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.Goal;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A route goal that is not one of the ore types. */
record BlockGoal(Block block) implements Goal {
	/** Containers, spawners and the like are used rather than mined; some blocks cannot be mined at all. */
	@Override
	public boolean doneOnArrival() {
		return block instanceof EntityBlock || block.defaultDestroyTime() < 0;
	}

	static boolean isAt(LiveGrid live, Pos pos, Goal goal) {
		BlockState state = live.state(pos.x(), pos.y(), pos.z());
		return state != null && matches(live, state, goal);
	}

	static boolean matches(LiveGrid live, BlockState state, Goal goal) {
		return goal instanceof BlockGoal other
				? state.getBlock() == other.block
				: Blocks.classify(live.level(), state) == Cell.of((OreType) goal);
	}

	static Component name(Goal goal) {
		return goal instanceof BlockGoal other
				? other.block.getName()
				: Component.translatable(((OreType) goal).translationKey());
	}

	static int color(Goal goal) {
		return goal instanceof BlockGoal other ? BlockIds.color(other.block) : ((OreType) goal).color;
	}
}
