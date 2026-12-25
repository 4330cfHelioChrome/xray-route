package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.BlockSearch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ItemDisplayWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** A searchable grid of every block; clicking a cell selects or deselects it. */
final class BlockListScreen extends Screen {
	private static final int COLUMNS = 9;
	private static final int ROWS = 6;
	private static final int CELL = 20;
	private static final int WIDTH = COLUMNS * CELL;
	private static final int GRID_TOP = 66;

	/** Shown first while the search field is empty. */
	private static final List<String> SUGGESTED = List.of(
			"chest", "trapped_chest", "ender_chest", "barrel", "shulker_box", "spawner",
			"trial_spawner", "vault", "end_portal_frame", "nether_portal", "ancient_debris", "budding_amethyst",
			"enchanting_table", "furnace", "hopper", "dispenser", "beacon", "suspicious_sand");

	private final Screen parent;
	private final List<BlockSearch.Entry> all = new ArrayList<>();
	/** What the grid shows. Kept until the search or view changes, so cells do not move on click. */
	private List<BlockSearch.Entry> shown = List.of();
	private boolean selectedOnly;
	private String query = "";
	private int scroll;
	private EditBox search;
	/** Everything below the search field; replaced on each change while the field itself stays. */
	private final List<AbstractWidget> dynamic = new ArrayList<>();

	BlockListScreen(Screen parent) {
		super(Component.translatable("xray-route.blocks.title"));
		this.parent = parent;
		for (Block block : BuiltInRegistries.BLOCK) {
			if (!block.defaultBlockState().isAir()) {
				all.add(new BlockSearch.Entry(BlockIds.id(block), block.getName().getString()));
			}
		}
		refilter();
	}

	private void refilter() {
		Set<String> selected = XrayRouteClient.config().blocks;
		List<BlockSearch.Entry> ordered = new ArrayList<>(all);
		ordered.sort(Comparator.<BlockSearch.Entry>comparingInt(e -> {
			if (selected.contains(e.id())) {
				return -1;
			}
			int i = SUGGESTED.indexOf(e.id().replace("minecraft:", ""));
			return i < 0 ? SUGGESTED.size() : i;
		}).thenComparing(BlockSearch.Entry::id));
		if (selectedOnly) {
			ordered.removeIf(e -> !selected.contains(e.id()));
		}
		shown = BlockSearch.search(ordered, query);
		scroll = 0;
	}

	@Override
	protected void init() {
		Set<String> selected = XrayRouteClient.config().blocks;
		int left = width / 2 - WIDTH / 2;
		addRenderableWidget(new StringWidget(left, 6, WIDTH, 10, title, font));

		search = new EditBox(font, left, 19, WIDTH, 20, Component.translatable("xray-route.blocks.search"));
		search.setMaxLength(64);
		search.setHint(Component.translatable("xray-route.blocks.search").withStyle(ChatFormatting.DARK_GRAY));
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			refilter();
			refresh();
		});
		addRenderableWidget(search);
		setInitialFocus(search);

		dynamic.clear(); // init() starts from an empty screen
		refresh();
	}

	private void refresh() {
		dynamic.forEach(this::removeWidget);
		dynamic.clear();
		Set<String> selected = XrayRouteClient.config().blocks;
		int left = width / 2 - WIDTH / 2;

		add(Button.builder(
				Component.translatable(selectedOnly ? "xray-route.blocks.showAll" : "xray-route.blocks.showSelected",
						selected.size()),
				b -> {
					selectedOnly = !selectedOnly;
					refilter();
					refresh();
				}).bounds(left, 42, WIDTH / 2 - 2, 20).build());
		Button clear = Button.builder(Component.translatable("xray-route.blocks.clear"), b -> {
			selected.clear();
			refilter();
			refresh();
		}).bounds(left + WIDTH / 2 + 2, 42, WIDTH / 2 - 2, 20).build();
		clear.active = !selected.isEmpty();
		add(clear);

		scroll = Math.clamp(scroll, 0, maxScroll());
		for (int i = 0; i < COLUMNS * ROWS && scroll * COLUMNS + i < shown.size(); i++) {
			addCell(shown.get(scroll * COLUMNS + i), left + i % COLUMNS * CELL, GRID_TOP + i / COLUMNS * CELL);
		}

		int bottom = GRID_TOP + ROWS * CELL + 4;
		Button up = Button.builder(Component.literal("<"), b -> scrollBy(-ROWS)).bounds(left, bottom, 30, 20).build();
		up.active = scroll > 0;
		add(up);
		Button down = Button.builder(Component.literal(">"), b -> scrollBy(ROWS))
				.bounds(left + WIDTH - 30, bottom, 30, 20).build();
		down.active = scroll < maxScroll();
		add(down);
		Component count = Component.translatable("xray-route.blocks.count", shown.size());
		add(new StringWidget(width / 2 - font.width(count) / 2, bottom + 6, font.width(count), 10,
				count, font));

		add(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(width / 2 - 75, bottom + 24, 150, 20).build());
		// Keep typing in the search field after clicking a button.
		setFocused(search);
	}

	private void add(AbstractWidget widget) {
		dynamic.add(widget);
		addRenderableWidget(widget);
	}

	private void addCell(BlockSearch.Entry entry, int x, int y) {
		Set<String> selected = XrayRouteClient.config().blocks;
		Block block = BlockIds.parse(entry.id()).orElseThrow();
		Item item = block.asItem();
		// Item stacks cannot be created before a world is loaded (Mod Menu on the title screen).
		boolean icon = minecraft.level != null && item != Items.AIR;
		String path = entry.id().substring(entry.id().indexOf(':') + 1);
		Component label = Component.literal(icon ? "" : path.substring(0, Math.min(2, path.length())));
		Component tooltip = Component.literal(entry.name() + "\n")
				.append(Component.literal(entry.id()).withStyle(ChatFormatting.GRAY));
		add(Button.builder(label, b -> {
			if (!selected.remove(entry.id())) {
				selected.add(entry.id());
			}
			refresh();
		}).bounds(x, y, CELL, CELL).tooltip(Tooltip.create(tooltip)).build());
		if (icon) {
			decorate(new ItemDisplayWidget(minecraft, x + 2, y + 2, 16, 16, CommonComponents.EMPTY,
					new ItemStack(item), false, false));
		}
		if (selected.contains(entry.id())) {
			decorate(new StringWidget(x + 12, y + 11, 8, 9,
					Component.literal("\u2714").withStyle(ChatFormatting.GREEN), font));
		}
	}

	/** Draws a widget over a cell. It is inactive, and added after the button, so clicks reach the button. */
	private void decorate(AbstractWidget widget) {
		widget.active = false;
		add(widget);
	}

	private int maxScroll() {
		return Math.max(0, (shown.size() + COLUMNS - 1) / COLUMNS - ROWS);
	}

	private void scrollBy(int rows) {
		int next = Math.clamp(scroll + rows, 0, maxScroll());
		if (next != scroll) {
			scroll = next;
			refresh();
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		scrollBy(vertical > 0 ? -1 : vertical < 0 ? 1 : 0);
		return true;
	}

	@Override
	public void onClose() {
		XrayRouteClient.settingsChanged();
		Compat.setScreen(minecraft, parent);
	}
}
