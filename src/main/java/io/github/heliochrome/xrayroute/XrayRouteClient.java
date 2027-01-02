package io.github.heliochrome.xrayroute;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.Pos;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
	/** How long a warning is given to be read. */
	private static final int READING_TICKS = 30;

	private static Config config;
	private static XrayRouteClient instance;

	private final Scanner scanner = new Scanner();
	private boolean enabled;
	private ClientLevel level;
	private List<Scanner.Found> ores = List.of();
	private List<Scanner.Target> targets = List.of();
	private List<HazardDetector.Hazard> hazards = List.of();
	private final RouteGuide route = new RouteGuide(this::message);
	private final ToolCheck toolCheck = new ToolCheck(this::message, this::remind);
	/** What the current route was planned for. */
	private Set<Object> goals = Set.of();
	private int ticksSinceScan = RESCAN_TICKS;
	private int ticks;
	private int hazardCooldown;
	/** A message that must not get lost when a drop or lava warning replaces it, or null. */
	private Component reminder;
	private int reminderTicks;
	/** Ticks left in which a drop or lava warning stays on screen. */
	private int hazardMessageTicks;
	private Component lastMessage = Component.empty();

	private KeyMapping toggleKey;
	private KeyMapping routeKey;
	private KeyMapping settingsKey;
	private KeyMapping espKey;
	private KeyMapping addBlockKey;
	private KeyMapping skipKey;
	private Hud hud;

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
		return List.of(toggleKey, routeKey, skipKey, espKey, addBlockKey, settingsKey);
	}

	Hud hud() {
		return hud;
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
		instance.hud.setOres(Map.of());
		instance.ticksSinceScan = RESCAN_TICKS;
		instance.updateGoals();
	}

	/** Plans the current route again when its goals were changed. */
	private void updateGoals() {
		Set<Object> now = goals();
		if (!now.equals(goals) && route.isActive()) {
			route.clear();
			if (!now.isEmpty()) {
				route.request();
			}
		}
		goals = now;
	}

	private static Set<Object> goals() {
		Set<Object> goals = new HashSet<>(config.goalOres());
		goals.addAll(config.goalBlocks());
		return goals;
	}

	@Override
	public void onInitializeClient() {
		instance = this;
		config = Config.load();
		if (config.rememberState) {
			enabled = config.xrayOn;
			EntityEsp.setEnabled(config.espOn);
		}
		goals = goals();
		hud = new Hud();
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("xray-route", "main"));
		toggleKey = key("toggle", InputConstants.KEY_X, category);
		routeKey = key("route", InputConstants.KEY_V, category);
		settingsKey = key("settings", InputConstants.KEY_B, category);
		espKey = key("esp", InputConstants.KEY_Z, category);
		addBlockKey = key("addBlock", InputConstants.KEY_N, category);
		skipKey = key("skip", InputConstants.KEY_J, category);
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
			setEnabled(!enabled);
			message(Component.translatable(enabled ? "xray-route.on" : "xray-route.off"));
			ticksSinceScan = RESCAN_TICKS;
		}
		while (espKey.consumeClick()) {
			EntityEsp.setEnabled(!EntityEsp.isEnabled());
			rememberState();
			message(Component.translatable(EntityEsp.isEnabled() ? "xray-route.esp.on" : "xray-route.esp.off"));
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
		while (skipKey.consumeClick()) {
			boolean skipped = enabled && route.skip();
			if (skipped) {
				scanNow();
			}
			message(Component.translatable(skipped ? "xray-route.route.skipped" : "xray-route.route.nothingToSkip"));
		}
		scan(player);
		showReminder();
		LiveGrid live = new LiveGrid(level);
		if (!enabled) {
			updateHud(live, player);
			hazards = List.of();
			return;
		}
		toolCheck.tick(client, player);
		if (++ticks % 4 == 0) {
			updateHazards(player);
		}
		if (route.tick(live, feet(player), config.autoReroute && player.onGround(), config.autoContinue)) {
			scanNow();
		}
		updateHud(live, player);
		try (var ignored = client.collectPerTickGizmos()) {
			Overlay.ores(live, ores);
			Overlay.blocks(live, targets, route.tracker(), player.getEyePosition());
			Overlay.hazards(hazards);
			Overlay.route(live, route.tracker(), player.getEyePosition());
		}
	}

	private void setEnabled(boolean on) {
		enabled = on;
		rememberState();
	}

	/** Keeps what is on for the next game start; written right away only when the user wants that. */
	private void rememberState() {
		config.xrayOn = enabled;
		config.espOn = EntityEsp.isEnabled();
		if (config.rememberState) {
			config.save();
		}
	}

	private void updateHud(LiveGrid live, LocalPlayer player) {
		hud.update(enabled, EntityEsp.isEnabled(), live, route.tracker(), player.getEyePosition());
	}

	private void clear() {
		hud.setOres(Map.of());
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
			setEnabled(true);
		}
		settingsChanged();
		message(Component.translatable(added ? "xray-route.blocks.added" : "xray-route.blocks.removed",
				block.getName()));
	}

	private void toggleRoute() {
		if (route.isActive()) {
			route.clear();
			message(Component.translatable("xray-route.route.cleared"));
		} else if (goals().isEmpty()) {
			message(Component.translatable("xray-route.route.noGoals"));
		} else {
			setEnabled(true);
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
			scanner.start(feet(player), config.radius, config.ores, BlockIds.resolve(config.blocks),
					config.goalOres(), BlockIds.resolve(config.goalBlocks()));
		}
		Scanner.Result result = scanner.tick(level);
		if (result == null) {
			return;
		}
		ticksSinceScan = 0;
		ores = result.ores();
		targets = result.blocks();
		hud.setOres(result.counts());
		route.onScan(result.snapshot(), config.maxVeins);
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
			hazardMessageTicks = READING_TICKS;
			reminderTicks = 0;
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

	private void remind(Component text) {
		reminder = text;
		reminderTicks = 0;
	}

	/** Shows the reminder after any drop or lava warning, and again if one cuts it short. */
	private void showReminder() {
		if (hazardMessageTicks > 0) {
			hazardMessageTicks--;
		} else if (reminder != null) {
			if (reminderTicks == 0) {
				message(reminder);
			}
			if (++reminderTicks >= READING_TICKS) {
				reminder = null;
			}
		}
	}

	/** For tests. */
	Component lastMessage() {
		return lastMessage;
	}

	private void message(Component text) {
		lastMessage = text;
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			Compat.overlayMessage(player, text);
		}
	}
}
