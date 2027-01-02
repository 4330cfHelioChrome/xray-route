package io.github.heliochrome.xrayroute.compat;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Calls whose names differ between Minecraft versions. */
public final class Compat {
	private Compat() {
	}

	/** Draws on the HUD. */
	public record Painter(GuiGraphicsExtractor graphics) {
		public void text(Font font, Component text, int x, int y, int color) {
			graphics.text(font, text, x, y, color);
		}

		public void item(ItemStack stack, int x, int y) {
			graphics.item(stack, x, y);
		}
	}

	public static void registerHud(Identifier id, Consumer<Painter> element) {
		HudElementRegistry.addLast(id, (graphics, delta) -> element.accept(new Painter(graphics)));
	}

	public static KeyMapping registerKey(KeyMapping key) {
		return KeyMappingHelper.registerKeyMapping(key);
	}

	public static void setScreen(Minecraft client, Screen screen) {
		client.gui.setScreen(screen);
	}

	public static void overlayMessage(LocalPlayer player, Component message) {
		player.sendOverlayMessage(message);
	}
}
