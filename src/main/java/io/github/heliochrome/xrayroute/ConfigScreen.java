package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.OreType;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class ConfigScreen extends Screen {
	private static final int WIDTH = 150;
	private static final int ROW = 21;
	private static final int TOP = 24;

	private final Screen parent;
	private int slot;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("xray-route.settings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Config config = XrayRouteClient.config();
		slot = 0;
		addRenderableWidget(new StringWidget(width / 2 - WIDTH, 8, WIDTH * 2, 12, title, font));

		for (OreType ore : OreType.values()) {
			option(() -> Component.translatable("xray-route.settings.ore",
							Component.translatable(ore.translationKey()), onOff(config.ores.contains(ore))),
					() -> {
						if (!config.ores.remove(ore)) {
							config.ores.add(ore);
						}
					});
		}
		option(() -> Component.translatable("xray-route.settings.radius", config.radius),
				() -> config.radius = Config.next(Config.RADII, config.radius));
		option(() -> Component.translatable("xray-route.settings.maxVeins", config.maxVeins),
				() -> config.maxVeins = Config.next(Config.VEIN_LIMITS, config.maxVeins));
		option(() -> Component.translatable("xray-route.settings.hazards", onOff(config.hazardWarning)),
				() -> config.hazardWarning = !config.hazardWarning);
		option(() -> Component.translatable("xray-route.settings.dropDepth", config.dropDepth),
				() -> config.dropDepth = Config.next(Config.DROP_DEPTHS, config.dropDepth));

		option(() -> Component.translatable("xray-route.settings.espPlayers", onOff(config.espPlayers)),
				() -> config.espPlayers = !config.espPlayers);
		option(() -> Component.translatable("xray-route.settings.espHostile", onOff(config.espHostile)),
				() -> config.espHostile = !config.espHostile);
		option(() -> Component.translatable("xray-route.settings.espPassive", onOff(config.espPassive)),
				() -> config.espPassive = !config.espPassive);
		option(() -> Component.translatable("xray-route.settings.blocks", config.blocks.size()),
				() -> Compat.setScreen(minecraft, new BlockListScreen(this)));

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(width / 2 - WIDTH / 2, TOP + (slot + 1) / 2 * ROW + 2, WIDTH, 20).build());
	}

	/** Adds a button in a two-column grid; its label is re-read after every click. */
	private void option(Supplier<Component> label, Runnable change) {
		int x = width / 2 + (slot % 2 == 0 ? -WIDTH - 2 : 2);
		int y = TOP + slot / 2 * ROW;
		slot++;
		addRenderableWidget(Button.builder(label.get(), button -> {
			change.run();
			button.setMessage(label.get());
		}).bounds(x, y, WIDTH, 20).build());
	}

	private static Component onOff(boolean on) {
		return on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
	}

	@Override
	public void onClose() {
		XrayRouteClient.settingsChanged();
		Compat.setScreen(minecraft, parent);
	}
}
