package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Warns before ore is lost to the wrong tool, and before the tool in hand breaks. */
final class ToolCheck {
	private static final int LOW_USES = 10;
	private static final int HOTBAR_SIZE = 9;
	/** Ticks between repeats of the message, so it stays visible while the player looks at the ore. */
	private static final int REPEAT_TICKS = 20;

	private final Consumer<Component> messages;
	/** For a message that is sent only once. */
	private final Consumer<Component> reminders;
	private boolean wasLow;
	private int repeat;

	ToolCheck(Consumer<Component> messages, Consumer<Component> reminders) {
		this.messages = messages;
		this.reminders = reminders;
	}

	void tick(Minecraft client, LocalPlayer player) {
		if (!XrayRouteClient.config().toolWarning || player.getAbilities().instabuild) {
			wasLow = false;
			return;
		}
		ItemStack held = player.getMainHandItem();
		int uses = held.getMaxDamage() - held.getDamageValue();
		boolean low = held.isDamageableItem() && uses <= LOW_USES;
		if (low && !wasLow) {
			reminders.accept(Component.translatable("xray-route.tool.low", held.getHoverName(), uses));
			player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, 0.5f);
		}
		wasLow = low;

		repeat--;
		BlockState ore = oreLookedAt(client);
		if (ore == null || canHarvest(held, ore)) {
			repeat = 0;
		} else if (repeat <= 0) {
			repeat = REPEAT_TICKS;
			int slot = harvestingSlot(player, ore);
			messages.accept(slot < 0
					? Component.translatable("xray-route.tool.none", ore.getBlock().getName())
					: Component.translatable("xray-route.tool.slot", ore.getBlock().getName(), slot + 1));
		}
	}

	private static BlockState oreLookedAt(Minecraft client) {
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		BlockState state = client.level.getBlockState(hit.getBlockPos());
		return Cell.isOre(Blocks.classify(client.level, state)) ? state : null;
	}

	private static boolean canHarvest(ItemStack tool, BlockState ore) {
		return !ore.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(ore);
	}

	/** Index of the first hotbar slot whose item can harvest the ore, or -1. */
	private static int harvestingSlot(LocalPlayer player, BlockState ore) {
		for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
			if (canHarvest(player.getInventory().getItem(slot), ore)) {
				return slot;
			}
		}
		return -1;
	}
}
