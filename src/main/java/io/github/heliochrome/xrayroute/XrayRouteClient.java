package io.github.heliochrome.xrayroute;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.RoutePlanner;
import io.github.heliochrome.xrayroute.core.Snapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class XrayRouteClient implements ClientModInitializer {
	private static final int RESCAN_TICKS = 40;
	private static final int HAZARD_DISTANCE = 5;

	private static Config config;
	private static XrayRouteClient instance;

	private final Scanner scanner = new Scanner();
	private boolean enabled;
	private ClientLevel level;
	private List<Scanner.Found> ores = List.of();
	private List<Scanner.Target> targets = List.of();
	private List<HazardDetector.Hazard> hazards = List.of();
	private List<RoutePlanner.Leg> route = new ArrayList<>();
	private boolean routeRequested;
	private CompletableFuture<List<RoutePlanner.Leg>> planning;
	private int ticksSinceScan = RESCAN_TICKS;
	private int ticks;

	private KeyMapping toggleKey;
	private KeyMapping routeKey;
	private KeyMapping settingsKey;
	private KeyMapping espKey;
	private KeyMapping addBlockKey;

	static Config config() {
		return config;
	}

	/** Called after settings change so old results are not shown. */
	static void settingsChanged() {
		config.save();
		instance.scanner.reset();
		instance.ores = List.of();
		instance.targets = List.of();
		instance.ticksSinceScan = RESCAN_TICKS;
	}

	@Override
	public void onInitializeClient() {
		instance = this;
		config = Config.load();
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("xray-route", "main"));
		toggleKey = key("toggle", InputConstants.KEY_X, category);
		routeKey = key("route", InputConstants.KEY_V, category);
		settingsKey = key("settings", InputConstants.KEY_B, category);
		espKey = key("esp", InputConstants.KEY_Z, category);
		addBlockKey = key("addBlock", InputConstants.KEY_N, category);
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category category) {
		return Compat.registerKey(new KeyMapping("key.xray-route." + name, code, category));
	}

	private void tick(Minecraft client) {
		if (client.level != level) {
			level = client.level;
			clear();
		}
		LocalPlayer player = client.player;
		if (player == null || level == null) {
			return;
		}
		while (toggleKey.consumeClick()) {
			enabled = !enabled;
			message(player, Component.translatable(enabled ? "xray-route.on" : "xray-route.off"));
			ticksSinceScan = RESCAN_TICKS;
		}
		while (espKey.consumeClick()) {
			message(player, Component.translatable(EntityEsp.toggle() ? "xray-route.esp.on" : "xray-route.esp.off"));
		}
		while (addBlockKey.consumeClick()) {
			toggleLookedAtBlock(client, player);
		}
		while (settingsKey.consumeClick()) {
			Compat.setScreen(client, new ConfigScreen(null));
		}
		while (routeKey.consumeClick()) {
			toggleRoute(player);
		}
		scan(player);
		finishPlanning(player);
		if (!enabled) {
			hazards = List.of();
			return;
		}
		if (++ticks % 4 == 0) {
			updateHazards(player);
		}
		LiveGrid live = new LiveGrid(level);
		route.removeIf(leg -> leg.vein().stream().noneMatch(p -> live.at(p) == Cell.of(leg.ore())));
		try (var ignored = client.collectPerTickGizmos()) {
			Overlay.ores(live, ores);
			Overlay.blocks(live, targets, player.getEyePosition());
			Overlay.hazards(hazards);
			Overlay.route(route);
		}
	}

	private void clear() {
		scanner.reset();
		ores = List.of();
		targets = List.of();
		hazards = List.of();
		route = new ArrayList<>();
		routeRequested = false;
		planning = null;
		ticksSinceScan = RESCAN_TICKS;
	}

	private void toggleLookedAtBlock(Minecraft client, LocalPlayer player) {
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			message(player, Component.translatable("xray-route.blocks.noTarget"));
			return;
		}
		Block block = level.getBlockState(hit.getBlockPos()).getBlock();
		String id = BlockIds.id(block);
		boolean added = !config.blocks.remove(id);
		if (added) {
			config.blocks.add(id);
			enabled = true;
		}
		settingsChanged();
		message(player, Component.translatable(added ? "xray-route.blocks.added" : "xray-route.blocks.removed",
				block.getName()));
	}

	private void toggleRoute(LocalPlayer player) {
		if (!route.isEmpty()) {
			route = new ArrayList<>();
			message(player, Component.translatable("xray-route.route.cleared"));
		} else if (!routeRequested && planning == null) {
			enabled = true;
			routeRequested = true;
			scanner.reset(); // plan from a scan centred on where the player stands now
			ticksSinceScan = RESCAN_TICKS;
			message(player, Component.translatable("xray-route.route.planning"));
		}
	}

	private void scan(LocalPlayer player) {
		if (!enabled) {
			return;
		}
		if (!scanner.isRunning()) {
			if (++ticksSinceScan < RESCAN_TICKS) {
				return;
			}
			scanner.start(feet(player), config.radius, BlockIds.resolve(config.blocks));
		}
		Scanner.Result result = scanner.tick(level, config.ores);
		if (result == null) {
			return;
		}
		ticksSinceScan = 0;
		ores = result.ores();
		targets = result.blocks();
		if (routeRequested) {
			routeRequested = false;
			Snapshot snapshot = result.snapshot();
			var wanted = java.util.Set.copyOf(config.ores);
			int maxVeins = config.maxVeins;
			planning = CompletableFuture.supplyAsync(
					() -> RoutePlanner.plan(snapshot, snapshot.center, wanted, maxVeins));
		}
	}

	private void finishPlanning(LocalPlayer player) {
		if (planning == null || !planning.isDone()) {
			return;
		}
		route = new ArrayList<>(planning.join());
		planning = null;
		int blocks = route.stream().mapToInt(leg -> leg.vein().size()).sum();
		message(player, route.isEmpty()
				? Component.translatable("xray-route.route.none")
				: Component.translatable("xray-route.route.ready", route.size(), blocks));
	}

	private void updateHazards(LocalPlayer player) {
		if (!config.hazardWarning) {
			hazards = List.of();
			return;
		}
		Direction facing = player.getDirection();
		List<HazardDetector.Hazard> found = HazardDetector.find(new LiveGrid(level), feet(player),
				facing.getStepX(), facing.getStepZ(), HAZARD_DISTANCE, config.dropDepth, player.getXRot() > 50);
		if (hazards.isEmpty() && !found.isEmpty()) {
			boolean lava = found.stream().anyMatch(h -> h.type() == HazardDetector.Type.LAVA);
			message(player, Component.translatable(lava ? "xray-route.warning.lava" : "xray-route.warning.drop"));
		}
		hazards = found;
	}

	/** The block the player's feet are in; rounds up on slabs and soul sand. */
	private static Pos feet(LocalPlayer player) {
		BlockPos p = BlockPos.containing(player.getX(), player.getY() + 0.2, player.getZ());
		return new Pos(p.getX(), p.getY(), p.getZ());
	}

	private static void message(LocalPlayer player, Component text) {
		Compat.overlayMessage(player, text);
	}
}
