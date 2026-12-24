package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Add block ids to search for, and remove them again. */
final class BlockListScreen extends Screen {
	private static final int WIDTH = 240;
	private static final int PER_PAGE = 6;

	private final Screen parent;
	private int page;
	private String typed = "";

	BlockListScreen(Screen parent) {
		super(Component.translatable("xray-route.blocks.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Config config = XrayRouteClient.config();
		int left = width / 2 - WIDTH / 2;
		addRenderableWidget(new StringWidget(left, 8, WIDTH, 12, title, font));

		EditBox input = new EditBox(font, left, 24, WIDTH - 64, 20, Component.translatable("xray-route.blocks.input"));
		input.setMaxLength(128);
		input.setResponder(text -> {
			typed = text;
			// Grey text after the cursor shows what "Add" would pick.
			input.setSuggestion(BlockIds.complete(text).map(id -> suffix(id, text))
					.orElse(text.isEmpty() ? "chest, spawner ..." : ""));
		});
		input.setValue(typed);
		input.setSuggestion(typed.isEmpty() ? "chest, spawner ..." : "");
		addRenderableWidget(input);
		addRenderableWidget(Button.builder(Component.translatable("xray-route.blocks.add"), b -> add())
				.bounds(left + WIDTH - 60, 24, 60, 20).build());

		List<String> ids = new ArrayList<>(config.blocks);
		int pages = Math.max(1, (ids.size() + PER_PAGE - 1) / PER_PAGE);
		page = Math.clamp(page, 0, pages - 1);
		for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < ids.size(); i++) {
			String id = ids.get(page * PER_PAGE + i);
			addRenderableWidget(Button.builder(Component.translatable("xray-route.blocks.remove", id), b -> {
				config.blocks.remove(id);
				rebuildWidgets();
			}).bounds(left, 50 + i * 22, WIDTH, 20).build());
		}
		if (pages > 1) {
			addRenderableWidget(Button.builder(Component.literal("<"), b -> {
				page--;
				rebuildWidgets();
			}).bounds(left, 188, 40, 20).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> {
				page++;
				rebuildWidgets();
			}).bounds(left + WIDTH - 40, 188, 40, 20).build());
		}
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(width / 2 - 75, 212, 150, 20).build());
	}

	private static String suffix(String id, String typed) {
		String shown = id.startsWith(typed) ? id : id.substring("minecraft:".length());
		return shown.substring(typed.length());
	}

	private void add() {
		BlockIds.parse(typed).or(() -> BlockIds.complete(typed).flatMap(BlockIds::parse)).ifPresent(block -> {
			XrayRouteClient.config().blocks.add(BlockIds.id(block));
			typed = "";
			rebuildWidgets();
		});
	}

	@Override
	public void onClose() {
		XrayRouteClient.settingsChanged();
		Compat.setScreen(minecraft, parent);
	}
}
