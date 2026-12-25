package io.github.heliochrome.xrayroute;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** A slider over whole numbers from min to max in steps. */
final class IntSlider extends AbstractSliderButton {
	private final String key;
	private final int min;
	private final int max;
	private final int step;
	private final IntConsumer setter;

	/** Uses the translation {@code key} for the label and {@code key.tooltip} for the tooltip. */
	IntSlider(int x, int y, int width, String key, int min, int max, int step, int current, IntConsumer setter) {
		super(x, y, width, 20, CommonComponents.EMPTY, (double) (Math.clamp(current, min, max) - min) / (max - min));
		this.key = key;
		this.min = min;
		this.max = max;
		this.step = step;
		this.setter = setter;
		setTooltip(Tooltip.create(Component.translatable(key + ".tooltip")));
		updateMessage();
	}

	private int current() {
		return Math.min(max, min + (int) Math.round(value * (max - min) / step) * step);
	}

	@Override
	protected void updateMessage() {
		setMessage(Component.translatable(key, current()));
	}

	@Override
	protected void applyValue() {
		setter.accept(current());
	}
}
