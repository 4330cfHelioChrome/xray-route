package io.github.heliochrome.xrayroute.compat;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Calls whose names differ between Minecraft versions. */
public final class Compat {
	private Compat() {
	}

	public static KeyMapping registerKey(KeyMapping key) {
		return KeyBindingHelper.registerKeyBinding(key);
	}

	public static void setScreen(Minecraft client, Screen screen) {
		client.setScreen(screen);
	}

	public static void overlayMessage(LocalPlayer player, Component message) {
		player.displayClientMessage(message, true);
	}
}
