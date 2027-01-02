package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.OreType;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class ConfigScreen extends Screen {
	private static final int WIDTH = 150;
	private static final int GAP = 4;
	private static final int ROW = 22;
	private static final int ORES_TOP = 32;
	private static final int OPTIONS_TOP = 58;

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
		centered(title, 6);
		centered(Component.translatable("xray-route.settings.ores"), 19);
		OreType[] ores = OreType.values();
		int left = width / 2 - ores.length * IconCells.SIZE / 2;
		for (int i = 0; i < ores.length; i++) {
			OreType ore = ores[i];
			IconCells.add(this::addRenderableWidget, left + i * IconCells.SIZE, ORES_TOP,
					BlockIds.parse(ore.blockId()).orElseThrow(), Component.translatable(ore.translationKey()),
					config.ores.contains(ore), () -> {
						if (!config.ores.remove(ore)) {
							config.ores.add(ore);
						}
						rebuildWidgets();
					});
		}

		slider("radius", Config.MIN_RADIUS, Config.MAX_RADIUS, 8, config.radius, v -> config.radius = v);
		button(Component.translatable("xray-route.settings.blocks", config.blocks.size()), "blocks",
				b -> Compat.setScreen(minecraft, new BlockListScreen(this)));
		slider("maxVeins", 1, Config.MAX_VEINS, 1, config.maxVeins, v -> config.maxVeins = v);
		toggle("autoReroute", () -> config.autoReroute, v -> config.autoReroute = v);
		toggle("autoContinue", () -> config.autoContinue, v -> config.autoContinue = v);
		toggle("toolWarning", () -> config.toolWarning, v -> config.toolWarning = v);
		toggle("hazards", () -> config.hazardWarning, v -> config.hazardWarning = v);
		toggle("hazardSound", () -> config.hazardSound, v -> config.hazardSound = v);
		slider("dropDepth", Config.MIN_DROP, Config.MAX_DROP, 1, config.dropDepth, v -> config.dropDepth = v);
		toggle("espPlayers", () -> config.espPlayers, v -> config.espPlayers = v);
		toggle("espHostile", () -> config.espHostile, v -> config.espHostile = v);
		toggle("espPassive", () -> config.espPassive, v -> config.espPassive = v);
		toggle("hud", () -> config.hud, v -> config.hud = v);
		toggle("rememberState", () -> config.rememberState, v -> config.rememberState = v);

		int bottom = OPTIONS_TOP + (slot + 1) / 2 * ROW;
		addRenderableWidget(Button.builder(Component.translatable("xray-route.settings.keys"),
				b -> Compat.setScreen(minecraft, new KeyBindsScreen(this)))
				.bounds(width / 2 - WIDTH - GAP / 2, bottom, WIDTH, 20)
				.tooltip(Tooltip.create(Component.translatable("xray-route.settings.keys.tooltip"))).build());

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(width / 2 + GAP / 2, bottom, WIDTH, 20).build());
	}

	private void centered(Component text, int y) {
		int textWidth = font.width(text);
		addRenderableWidget(new StringWidget(width / 2 - textWidth / 2, y, textWidth, 10, text, font));
	}

	/** Position of the next option in the two-column grid. */
	private int nextX() {
		return slot % 2 == 0 ? width / 2 - WIDTH - GAP / 2 : width / 2 + GAP / 2;
	}

	private int nextY() {
		return OPTIONS_TOP + slot / 2 * ROW;
	}

	private void slider(String name, int min, int max, int step, int current, java.util.function.IntConsumer setter) {
		addRenderableWidget(new IntSlider(nextX(), nextY(), WIDTH, "xray-route.settings." + name, min, max, step,
				current, setter));
		slot++;
	}

	private void toggle(String name, BooleanSupplier getter, Consumer<Boolean> setter) {
		button(toggleLabel(name, getter), name, b -> {
			setter.accept(!getter.getAsBoolean());
			b.setMessage(toggleLabel(name, getter));
		});
	}

	private static Component toggleLabel(String name, BooleanSupplier getter) {
		return Component.translatable("xray-route.settings." + name,
				getter.getAsBoolean() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
	}

	private void button(Component label, String name, Button.OnPress action) {
		addRenderableWidget(Button.builder(label, action).bounds(nextX(), nextY(), WIDTH, 20)
				.tooltip(Tooltip.create(Component.translatable("xray-route.settings." + name + ".tooltip"))).build());
		slot++;
	}

	@Override
	public void onClose() {
		Compat.setScreen(minecraft, parent);
	}

	/** Runs however the screen goes away, for example when the player dies with it open. */
	@Override
	public void removed() {
		XrayRouteClient.settingsChanged();
	}
}
