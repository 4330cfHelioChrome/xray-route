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
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;

/** A searchable grid of every block; clicking a cell selects or deselects it. */
final class BlockListScreen extends Screen {
	private static final int COLUMNS = 9;
	private static final int ROWS = 6;
	private static final int CELL = IconCells.SIZE;
	private static final int WIDTH = COLUMNS * CELL;
	private static final int GRID_TOP = 66;

	/** Shown first while the search field is empty. */
	private static final List<String> SUGGESTED = List.of(
			"chest", "trapped_chest", "ender_chest", "barrel", "shulker_box", "spawner",
			"trial_spawner", "vault", "end_portal_frame", "nether_portal", "ancient_debris", "budding_amethyst",
			"enchanting_table", "furnace", "hopper", "dispenser", "beacon", "suspicious_sand");

	private final Screen parent;
	private final boolean forRoute;
	private final List<BlockSearch.Entry> all = new ArrayList<>();
	/** What the grid shows. Kept until the search or view changes, so cells do not move on click. */
	private List<BlockSearch.Entry> shown = List.of();
	private boolean selectedOnly;
	private String query = "";
	private int scroll;
	private EditBox search;
	private boolean refocus;
	/** Everything below the search field; replaced on each change while the field itself stays. */
	private final List<AbstractWidget> dynamic = new ArrayList<>();

	/** @param forRoute whether to pick the goals of the route instead of the blocks to show */
	BlockListScreen(Screen parent, boolean forRoute) {
		super(Component.translatable(forRoute ? "xray-route.blocks.routeTitle" : "xray-route.blocks.title"));
		this.parent = parent;
		this.forRoute = forRoute;
		for (Block block : BuiltInRegistries.BLOCK) {
			if (!block.defaultBlockState().isAir() && !(forRoute && block instanceof LiquidBlock)) {
				all.add(new BlockSearch.Entry(BlockIds.id(block), block.getName().getString()));
			}
		}
		refilter();
	}

	private Set<String> selected() {
		Config config = XrayRouteClient.config();
		return forRoute ? config.goalBlocks() : config.blocks;
	}

	/** The selection to change; the route gets its own one on the first change. */
	private Set<String> edit() {
		if (forRoute) {
			XrayRouteClient.config().separateRoute();
		}
		return selected();
	}

	private void refilter() {
		Set<String> selected = selected();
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
		Set<String> selected = selected();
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
			edit().clear();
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
		refocus = true;
	}

	/** The game focuses a clicked button after running its action, so the focus is moved back a tick later. */
	@Override
	public void tick() {
		if (refocus) {
			refocus = false;
			setFocused(search);
		}
	}

	String searchText() {
		return search.getValue();
	}

	private void add(AbstractWidget widget) {
		dynamic.add(widget);
		addRenderableWidget(widget);
	}

	private void addCell(BlockSearch.Entry entry, int x, int y) {
		Set<String> selected = selected();
		IconCells.add(this::add, x, y, BlockIds.parse(entry.id()).orElseThrow(), Component.literal(entry.name()),
				selected.contains(entry.id()) ? ChatFormatting.GREEN : null, () -> {
					if (!edit().remove(entry.id())) {
						edit().add(entry.id());
					}
					refresh();
				});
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
		Compat.setScreen(minecraft, parent);
	}

	@Override
	public void removed() {
		XrayRouteClient.settingsChanged();
	}
}
