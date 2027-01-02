package io.github.heliochrome.xrayroute;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heliochrome.xrayroute.core.Goal;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;

/** Plays through every feature in a real client. Screenshots go to build/run/clientGameTest/screenshots. */
public final class XrayRouteGameTest implements FabricClientGameTest {
	private static final Pos DIAMOND = new Pos(7, -40, 0);

	@Override
	public void runTest(ClientGameTestContext context) {
		// Mod Menu can open the screens before any world is loaded.
		context.setScreen(() -> new ConfigScreen(null));
		context.waitTicks(3);
		context.takeScreenshot("title-settings");
		context.setScreen(() -> new BlockListScreen(null, false));
		context.waitTicks(3);

		try (var world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode creative @a");
			server.runCommand("difficulty normal");
			// A stone mountain with a small cave, a hidden shaft ahead and ores behind it.
			server.runCommand("fill -6 -60 -8 14 -36 8 stone");
			server.runCommand("fill -2 -40 -2 1 -38 2 air");
			server.runCommand("fill 4 -48 -1 5 -41 1 air");
			server.runCommand("setblock 7 -40 0 diamond_ore");
			server.runCommand("setblock 7 -39 0 diamond_ore");
			server.runCommand("setblock 9 -40 5 iron_ore");
			server.runCommand("setblock 10 -38 -5 chest");
			server.runCommand("setblock 1 -39 0 glowstone");
			server.runCommand("summon zombie 11 -60 12 {NoAI:1b,PersistenceRequired:1b}");
			server.runCommand("tp @a 0.5 -40 0.5 -90 0");
			context.waitTicks(20);

			xray(context);
			route(context, server);
			customBlocks(context);
			entityEsp(context);
			skipAndContinue(context, server);
			separateGoals(context, server);
			tools(context, server);
			rememberState(context);
			keyBinds(context);
		}
	}

	private static void xray(ClientGameTestContext context) {
		check(context, "nothing is scanned while off", mod -> mod.ores().isEmpty());
		context.getInput().pressKey(InputConstants.KEY_X);
		await(context, mod -> mod.ores().size() == 3);
		await(context, mod -> mod.hazards().stream().anyMatch(h -> h.type() == HazardDetector.Type.DROP));
		context.takeScreenshot("xray");
	}

	private static void route(ClientGameTestContext context, TestServerContext server) {
		context.getInput().pressKey(InputConstants.KEY_V);
		await(context, mod -> mod.route().legs().size() == 2);
		check(context, "the bigger vein comes first",
				mod -> mod.route().legs().get(0).goal() == OreType.DIAMOND
						&& mod.route().legs().get(0).vein().contains(DIAMOND));
		context.waitTicks(5);
		check(context, "the HUD shows the next vein",
				mod -> mod.hud().routeText().getString().startsWith("Next: Diamond x2 "));
		context.takeScreenshot("route");

		server.runCommand("setblock 7 -40 0 air");
		server.runCommand("setblock 7 -39 0 air");
		await(context, mod -> mod.route().legs().size() == 1);

		server.runCommand("tp @a -12.5 -60 0.5 -90 0");
		await(context, mod -> mod.route().legs().size() == 1
				&& mod.route().legs().get(0).path().get(0).x() == -13);
		context.waitTicks(5);
		context.takeScreenshot("rerouted");

		context.getInput().pressKey(InputConstants.KEY_V);
		await(context, mod -> !mod.route().isActive());
	}

	private static void customBlocks(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_B);
		context.waitTicks(5);
		context.takeScreenshot("settings");
		BlockListScreen picker = context.computeOnClient(client -> new BlockListScreen(null, false));
		context.setScreen(() -> picker);
		context.waitTicks(5);
		// The first cell is the chest: it leads the suggestions.
		double[] cell = context.computeOnClient(client -> {
			double scale = client.getWindow().getGuiScale();
			return new double[] {(client.getWindow().getGuiScaledWidth() / 2 - 80) * scale, 76 * scale};
		});
		context.getInput().setCursorPos(cell[0], cell[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		check(context, "clicking a cell selects it", mod -> XrayRouteClient.config().blocks.contains("minecraft:chest"));
		context.getInput().typeChars("shulker");
		context.waitTicks(3);
		checkClient(context, "typing goes to the search field after a click",
				client -> picker.searchText().equals("shulker"));
		context.takeScreenshot("block-picker");
		context.setScreen(() -> null);
		await(context, mod -> mod.targets().size() == 1);
		context.waitTicks(5);
		context.takeScreenshot("custom-blocks");
	}

	private static void entityEsp(ClientGameTestContext context) {
		checkClient(context, "no glow while off", client -> !client.shouldEntityAppearGlowing(zombie(client)));
		context.getInput().pressKey(InputConstants.KEY_Z);
		context.waitTicks(5);
		checkClient(context, "hostile mobs glow red", client -> client.shouldEntityAppearGlowing(zombie(client))
				&& zombie(client).getTeamColor() == 0xFF5555);
		checkClient(context, "the player does not glow", client -> !client.shouldEntityAppearGlowing(client.player));
		context.takeScreenshot("entity-esp");
	}

	private static void skipAndContinue(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @a 0.5 -40 0.5 -90 0");
		server.runCommand("setblock 7 -40 0 diamond_ore");
		server.runCommand("setblock 2 -40 1 gold_ore");
		context.waitTicks(10);
		context.getInput().pressKey(InputConstants.KEY_V);
		await(context, mod -> mod.route().legs().size() == 4); // three ores and the chest that is shown
		Goal first = context.computeOnClient(client -> XrayRouteClient.instance().route().legs().get(0).goal());
		context.getInput().pressKey(InputConstants.KEY_J);
		await(context, mod -> !mod.route().isPlanning());
		check(context, "the skipped vein is left out", mod -> mod.route().legs().size() == 3
				&& mod.route().legs().stream().noneMatch(leg -> leg.goal() == first));

		// Mine everything in the route; new ore must get a new route without a key press.
		server.runCommand("setblock 9 -40 5 stone");
		server.runCommand("setblock 7 -40 0 stone");
		server.runCommand("setblock 2 -40 -2 iron_ore");
		server.runCommand("setblock 10 -38 -5 stone");
		await(context, mod -> mod.route().legs().size() == 1
				&& mod.route().legs().get(0).vein().contains(new Pos(2, -40, -2)));
		server.runCommand("setblock 10 -38 -5 chest");
		context.getInput().pressKey(InputConstants.KEY_V);
		await(context, mod -> !mod.route().isActive());
	}

	private static void separateGoals(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("setblock 9 -40 5 emerald_ore");
		// Clicking an ore in the Route row separates the route from what is shown.
		context.setScreen(() -> new ConfigScreen(null));
		context.waitTicks(3);
		double[] coal = context.computeOnClient(client -> {
			double scale = client.getWindow().getGuiScale();
			return new double[] {(client.getWindow().getGuiScaledWidth() / 2 - 102) * scale, 47 * scale};
		});
		context.getInput().setCursorPos(coal[0], coal[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		checkClient(context, "only the route gets coal", client -> {
			Config config = XrayRouteClient.config();
			return config.separateRoute && config.routeOres.contains(OreType.COAL) && !config.ores.contains(OreType.COAL)
					&& config.routeOres.containsAll(config.ores) && config.routeBlocks.equals(config.blocks);
		});
		context.runOnClient(client -> {
			Config config = XrayRouteClient.config();
			config.routeOres.clear();
			config.routeOres.add(OreType.EMERALD);
			XrayRouteClient.settingsChanged();
		});
		context.setScreen(() -> new ConfigScreen(null));
		context.waitTicks(3);
		context.takeScreenshot("separate-goals");
		context.setScreen(() -> null);
		context.getInput().pressKey(InputConstants.KEY_V);
		await(context, mod -> mod.route().legs().size() == 2);
		check(context, "the route ignores ore that is only shown", mod -> mod.route().legs().stream()
				.allMatch(leg -> leg.goal() == OreType.EMERALD || leg.goal() instanceof BlockGoal));
		check(context, "ore that is only a goal is not listed", mod -> mod.ores().stream()
				.noneMatch(found -> found.ore() == OreType.EMERALD));
		context.waitTicks(5);
		context.takeScreenshot("separate-route");

		// Changing the goals updates the route; chests are done on arrival.
		context.runOnClient(client -> {
			XrayRouteClient.config().routeOres.clear();
			XrayRouteClient.settingsChanged();
		});
		await(context, mod -> mod.route().legs().size() == 1
				&& mod.route().legs().get(0).goal() instanceof BlockGoal);
		server.runCommand("fill 9 -38 -5 9 -37 -5 air");
		server.runCommand("tp @a 9.5 -38 -4.5 -90 0");
		await(context, mod -> !mod.route().isActive());
		context.runOnClient(client -> {
			XrayRouteClient.config().separateRoute = false;
			XrayRouteClient.settingsChanged();
		});
	}

	private static void tools(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("setblock 1 -39 0 diamond_ore");
		server.runCommand("item replace entity @a hotbar.0 with stone_pickaxe");
		server.runCommand("item replace entity @a hotbar.4 with iron_pickaxe[damage=245]");
		server.runCommand("tp @a 0.5 -40 0.5 -90 0");
		context.waitFor(client -> "Wrong tool for Diamond Ore: use slot 5".equals(lastMessage()));
		context.takeScreenshot("wrong-tool");
		context.getInput().pressKey(InputConstants.KEY_5);
		context.waitFor(client -> lastMessage().startsWith("Iron Pickaxe is about to break"));
		context.takeScreenshot("tool-low");
		// Turning away and back triggers a drop warning, in whatever order the two come.
		server.runCommand("tp @a 0.5 -40 0.5 90 0");
		context.waitTicks(40);
		context.getInput().pressKey(InputConstants.KEY_1);
		context.waitTicks(5);
		server.runCommand("tp @a 0.5 -40 0.5 -90 0");
		context.getInput().pressKey(InputConstants.KEY_5);
		context.waitFor(client -> lastMessage().startsWith("WARNING: drop"));
		context.waitFor(client -> lastMessage().startsWith("Iron Pickaxe is about to break"));
		context.getInput().pressKey(InputConstants.KEY_F1);
		context.waitTicks(3);
		context.takeScreenshot("hud-hidden");
		context.getInput().pressKey(InputConstants.KEY_F1);
		server.runCommand("gamemode creative @a");
		context.waitTicks(10);
	}

	private static void rememberState(ClientGameTestContext context) {
		context.runOnClient(client -> XrayRouteClient.config().rememberState = true);
		context.getInput().pressKey(InputConstants.KEY_Z);
		context.waitTicks(3);
		checkClient(context, "what is on is saved", client -> Config.load().xrayOn && !Config.load().espOn);
		context.getInput().pressKey(InputConstants.KEY_Z);
		context.waitTicks(3);
		checkClient(context, "a change is saved", client -> Config.load().espOn);
	}

	private static String lastMessage() {
		return XrayRouteClient.instance().lastMessage().getString();
	}

	private static void keyBinds(ClientGameTestContext context) {
		KeyBindsScreen screen = context.computeOnClient(client -> new KeyBindsScreen(new ConfigScreen(null)));
		context.setScreen(() -> screen);
		context.waitTicks(3);
		checkClient(context, "default keys show no conflict",
				client -> XrayRouteClient.instance().keys().stream().allMatch(key -> screen.conflicts(key).isEmpty()));
		context.takeScreenshot("key-binds");

		listen(context, screen);
		context.takeScreenshot("key-binds-waiting");
		context.getInput().pressKey(InputConstants.KEY_K);
		context.waitTicks(3);
		check(context, "the new key is used", mod -> toggleKey(mod).saveString().equals("key.keyboard.k"));
		checkClient(context, "the new key is saved", client -> {
			try {
				return java.nio.file.Files.readString(client.gameDirectory.toPath().resolve("options.txt"))
						.contains("key_key.xray-route.toggle:key.keyboard.k");
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});

		listen(context, screen);
		context.getInput().pressKey(InputConstants.KEY_E);
		context.waitTicks(3);
		checkClient(context, "a key the game uses shows a conflict",
				client -> screen.conflicts(toggleKey(XrayRouteClient.instance())).size() == 1);
		context.takeScreenshot("key-binds-conflict");

		listen(context, screen);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
		context.waitTicks(3);
		check(context, "mouse buttons can be used", mod -> toggleKey(mod).saveString().equals("key.mouse.middle"));

		listen(context, screen);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(context, "Escape removes the key", mod -> toggleKey(mod).isUnbound());
		context.waitForScreen(KeyBindsScreen.class);

		listen(context, screen);
		context.getInput().pressKey(InputConstants.KEY_K);
		context.setScreen(() -> null);
		context.waitTicks(3);
		boolean before = context.computeOnClient(client -> XrayRouteClient.instance().isEnabled());
		context.getInput().pressKey(InputConstants.KEY_K);
		await(context, mod -> mod.isEnabled() != before);
		context.getInput().pressKey(InputConstants.KEY_X);
		context.waitTicks(3);
		check(context, "the old key does nothing", mod -> mod.isEnabled() != before);

		context.setScreen(() -> screen);
		context.clickScreenButton("xray-route.keys.resetAll");
		context.waitTicks(3);
		check(context, "reset restores the default", mod -> toggleKey(mod).isDefault());
	}

	private static void listen(ClientGameTestContext context, KeyBindsScreen screen) {
		context.runOnClient(client -> screen.listenFor(toggleKey(XrayRouteClient.instance())));
		context.waitTicks(3);
	}

	private static KeyMapping toggleKey(XrayRouteClient mod) {
		return mod.keys().get(0);
	}

	private static Entity zombie(Minecraft client) {
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof Enemy) {
				return entity;
			}
		}
		throw new AssertionError("The zombie is missing");
	}

	private static void await(ClientGameTestContext context, Predicate<XrayRouteClient> condition) {
		context.waitFor(client -> condition.test(XrayRouteClient.instance()));
	}

	private static void check(ClientGameTestContext context, String what, Predicate<XrayRouteClient> condition) {
		checkClient(context, what, client -> condition.test(XrayRouteClient.instance()));
	}

	private static void checkClient(ClientGameTestContext context, String what, Predicate<Minecraft> condition) {
		if (!context.computeOnClient(condition::test)) {
			throw new AssertionError(what);
		}
	}
}
