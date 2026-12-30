package io.github.heliochrome.xrayroute;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heliochrome.xrayroute.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Changes this mod's keys. They are the same bindings as in the vanilla Controls menu. */
final class KeyBindsScreen extends Screen {
	private static final int NAME_WIDTH = 170;
	private static final int KEY_WIDTH = 80;
	private static final int RESET_WIDTH = 46;
	private static final int GAP = 4;
	private static final int ROW = 24;
	private static final int TOP = 48;

	private final Screen parent;
	/** The binding that takes the next key or mouse button, or null. */
	private KeyMapping waiting;

	KeyBindsScreen(Screen parent) {
		super(Component.translatable("xray-route.keys.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		centered(title, 10);
		centered(Component.translatable(waiting == null ? "xray-route.keys.hint" : "xray-route.keys.waiting")
				.withStyle(ChatFormatting.GRAY), 26);
		List<KeyMapping> keys = XrayRouteClient.instance().keys();
		int left = width / 2 - (NAME_WIDTH + KEY_WIDTH + RESET_WIDTH + 2 * GAP) / 2;
		for (int i = 0; i < keys.size(); i++) {
			addRow(keys.get(i), left, TOP + i * ROW);
		}

		int bottom = TOP + keys.size() * ROW + 10;
		Button resetAll = Button.builder(Component.translatable("xray-route.keys.resetAll"), b -> {
			keys.forEach(key -> key.setKey(key.getDefaultKey()));
			changed();
		}).bounds(width / 2 - 150 - GAP / 2, bottom, 150, 20).build();
		resetAll.active = keys.stream().anyMatch(key -> !key.isDefault());
		addRenderableWidget(resetAll);
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(width / 2 + GAP / 2, bottom, 150, 20).build());
	}

	private void addRow(KeyMapping key, int x, int y) {
		Component name = Component.translatable(key.getName());
		addRenderableWidget(new StringWidget(x, y + 5, Math.min(NAME_WIDTH, font.width(name)), 10, name, font));

		List<Component> conflicts = conflicts(key);
		Component label = key.getTranslatedKeyMessage();
		if (key == waiting) {
			label = Component.literal("> ... <").withStyle(ChatFormatting.YELLOW);
		} else if (!conflicts.isEmpty()) {
			label = label.copy().withStyle(ChatFormatting.RED);
		}
		Button change = Button.builder(label, b -> listenFor(key)).bounds(x + NAME_WIDTH + GAP, y, KEY_WIDTH, 20).build();
		if (!conflicts.isEmpty()) {
			var text = Component.translatable("xray-route.keys.conflict");
			conflicts.forEach(other -> text.append("\n- ").append(other));
			change.setTooltip(Tooltip.create(text));
		}
		addRenderableWidget(change);

		Button reset = Button.builder(Component.translatable("xray-route.keys.reset"), b -> {
			key.setKey(key.getDefaultKey());
			changed();
		}).bounds(x + NAME_WIDTH + KEY_WIDTH + 2 * GAP, y, RESET_WIDTH, 20).build();
		reset.active = !key.isDefault();
		addRenderableWidget(reset);
	}

	private void centered(Component text, int y) {
		int textWidth = font.width(text);
		addRenderableWidget(new StringWidget(width / 2 - textWidth / 2, y, textWidth, 10, text, font));
	}

	/**
	 * Names of the other bindings, of the game or any mod, that use the same key. Like vanilla, two
	 * defaults do not count. Debug keys only work together with F3, so they do not count either.
	 */
	List<Component> conflicts(KeyMapping key) {
		List<Component> names = new ArrayList<>();
		if (!key.isUnbound()) {
			for (KeyMapping other : minecraft.options.keyMappings) {
				if (other != key && key.same(other) && other.getCategory() != KeyMapping.Category.DEBUG
						&& !(key.isDefault() && other.isDefault())) {
					names.add(Component.translatable(other.getName()));
				}
			}
		}
		return names;
	}

	void listenFor(KeyMapping key) {
		waiting = key;
		rebuildWidgets();
	}

	private void assign(InputConstants.Key input) {
		waiting.setKey(input);
		changed();
	}

	private void changed() {
		waiting = null;
		KeyMapping.resetMapping();
		minecraft.options.save();
		rebuildWidgets();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (waiting == null) {
			return super.keyPressed(event);
		}
		// Escape removes the key, as in the vanilla menu.
		assign(event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event));
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (waiting == null) {
			return super.mouseClicked(event, doubleClick);
		}
		assign(InputConstants.Type.MOUSE.getOrCreate(event.button()));
		return true;
	}

	@Override
	public void onClose() {
		Compat.setScreen(minecraft, parent);
	}
}
