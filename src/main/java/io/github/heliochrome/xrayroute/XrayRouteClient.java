package io.github.heliochrome.xrayroute;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.Pos;
import java.util.List;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class XrayRouteClient implements ClientModInitializer {
	private static final int RESCAN_TICKS = 40;
	private static final int HAZARD_DISTANCE = 5;
	/** Hazard checks (every 4 ticks) before another warning, so it does not repeat while turning. */
	private static final int HAZARD_COOLDOWN = 8;

	private static Config config;
	private static XrayRouteClient instance;

	private final Scanner scanner = new Scanner();
	private boolean enabled;
	private ClientLevel level;
	private List<Scanner.Found> ores = List.of();
	private List<Scanner.Target> targets = List.of();
	private List<HazardDetector.Hazard> hazards = List.of();
	private final RouteGuide route = new RouteGuide(this::message);
	private int ticksSinceScan = RESCAN_TICKS;
	private int ticks;
	private int hazardCooldown;

	private KeyMapping toggleKey;
	private KeyMapping routeKey;
	private KeyMapping settingsKey;
	private KeyMapping espKey;
	private KeyMapping addBlockKey;

	static XrayRouteClient instance() {
		return instance;
	}

	List<Scanner.Found> ores() {
		return ores;
	}

	List<Scanner.Target> targets() {
		return targets;
	}

	List<HazardDetector.Hazard> hazards() {
		return hazards;
	}

	boolean isEnabled() {
		return enabled;
	}

	/** This mod's key bindings, in the order the settings show them. */
	List<KeyMapping> keys() {
		return List.of(toggleKey, routeKey, espKey, addBlockKey, settingsKey);
	}

	RouteGuide route() {
		return route;
	}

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
			message(Component.translatable(enabled ? "xray-route.on" : "xray-route.off"));
			ticksSinceScan = RESCAN_TICKS;
		}
		while (espKey.consumeClick()) {
			message(Component.translatable(EntityEsp.toggle() ? "xray-route.esp.on" : "xray-route.esp.off"));
		}
		while (addBlockKey.consumeClick()) {
			toggleLookedAtBlock(client, player);
		}
		while (settingsKey.consumeClick()) {
			Compat.setScreen(client, new ConfigScreen(null));
		}
		while (routeKey.consumeClick()) {
			toggleRoute();
		}
		scan(player);
		if (!enabled) {
			hazards = List.of();
			return;
		}
		if (++ticks % 4 == 0) {
			updateHazards(player);
		}
		LiveGrid live = new LiveGrid(level);
		if (route.tick(live, feet(player), config.autoReroute && player.onGround())) {
			scanNow();
		}
		try (var ignored = client.collectPerTickGizmos()) {
			Overlay.ores(live, ores);
			Overlay.blocks(live, targets, player.getEyePosition());
			Overlay.hazards(hazards);
			Overlay.route(live, route.tracker(), player.getEyePosition());
		}
	}

	private void clear() {
		scanner.reset();
		ores = List.of();
		targets = List.of();
		hazards = List.of();
		route.clear();
		ticksSinceScan = RESCAN_TICKS;
	}

	private void toggleLookedAtBlock(Minecraft client, LocalPlayer player) {
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			message(Component.translatable("xray-route.blocks.noTarget"));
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
		message(Component.translatable(added ? "xray-route.blocks.added" : "xray-route.blocks.removed",
				block.getName()));
	}

	private void toggleRoute() {
		if (route.isActive()) {
			route.clear();
			message(Component.translatable("xray-route.route.cleared"));
		} else if (config.ores.isEmpty()) {
			message(Component.translatable("xray-route.route.noOres"));
		} else {
			enabled = true;
			route.request();
			scanNow();
		}
	}

	/** Restarts the scan centred on where the player stands now. */
	private void scanNow() {
		scanner.reset();
		ticksSinceScan = RESCAN_TICKS;
	}

	private void scan(LocalPlayer player) {
		if (!enabled) {
			return;
		}
		if (!scanner.isRunning()) {
			if (++ticksSinceScan < RESCAN_TICKS) {
				return;
			}
			scanner.start(feet(player), config.radius, config.ores, BlockIds.resolve(config.blocks));
		}
		Scanner.Result result = scanner.tick(level);
		if (result == null) {
			return;
		}
		ticksSinceScan = 0;
		ores = result.ores();
		targets = result.blocks();
		route.onScan(result.snapshot(), config.ores, config.maxVeins);
	}

	private void updateHazards(LocalPlayer player) {
		// Falling is no danger while flying.
		if (!config.hazardWarning || player.getAbilities().flying || player.isFallFlying()) {
			hazards = List.of();
			return;
		}
		Direction facing = player.getDirection();
		List<HazardDetector.Hazard> found = HazardDetector.find(new LiveGrid(level), feet(player),
				facing.getStepX(), facing.getStepZ(), HAZARD_DISTANCE, config.dropDepth, player.getXRot() > 50);
		hazardCooldown--;
		if (hazards.isEmpty() && !found.isEmpty() && hazardCooldown <= 0) {
			hazardCooldown = HAZARD_COOLDOWN;
			boolean lava = found.stream().anyMatch(h -> h.type() == HazardDetector.Type.LAVA);
			message(Component.translatable(lava ? "xray-route.warning.lava" : "xray-route.warning.drop"));
			if (config.hazardSound) {
				player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, lava ? 0.6f : 0.9f);
			}
		}
		hazards = found;
	}

	/** The block the player's feet are in; rounds up on slabs and soul sand. */
	private static Pos feet(LocalPlayer player) {
		BlockPos p = BlockPos.containing(player.getX(), player.getY() + 0.2, player.getZ());
		return new Pos(p.getX(), p.getY(), p.getZ());
	}

	private void message(Component text) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			Compat.overlayMessage(player, text);
		}
	}
}
