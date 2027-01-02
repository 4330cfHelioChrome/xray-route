package io.github.heliochrome.xrayroute;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ItemDisplayWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** Square toggle buttons showing a block, with a check mark when selected. */
final class IconCells {
	static final int SIZE = 20;

	private IconCells() {
	}

	/**
	 * Passes the widgets that make up one cell to {@code screen}, in drawing order.
	 *
	 * @param check color of the check mark, or null when not selected
	 */
	static void add(Consumer<AbstractWidget> screen, int x, int y, Block block, Component name, ChatFormatting check,
			Runnable toggle) {
		Minecraft client = Minecraft.getInstance();
		Item item = block.asItem();
		// Item stacks cannot be created before a world is loaded (Mod Menu on the title screen).
		boolean icon = client.level != null && item != Items.AIR;
		String id = BlockIds.id(block);
		String path = id.substring(id.indexOf(':') + 1);
		Component label = Component.literal(icon ? "" : path.substring(0, Math.min(2, path.length())));
		Component tooltip = Component.empty().append(name).append("\n")
				.append(Component.literal(id).withStyle(ChatFormatting.GRAY));
		screen.accept(Button.builder(label, b -> toggle.run()).bounds(x, y, SIZE, SIZE)
				.tooltip(Tooltip.create(tooltip)).build());
		if (icon) {
			decorate(screen, new ItemDisplayWidget(client, x + 2, y + 2, 16, 16, CommonComponents.EMPTY,
					new ItemStack(item), false, false));
		}
		if (check != null) {
			decorate(screen, new StringWidget(x + 12, y + 11, 8, 9,
					Component.literal("\u2714").withStyle(check), client.font));
		}
	}

	/** Inactive, and added after the button, so clicks reach the button. */
	private static void decorate(Consumer<AbstractWidget> screen, AbstractWidget widget) {
		widget.active = false;
		screen.accept(widget);
	}
}
