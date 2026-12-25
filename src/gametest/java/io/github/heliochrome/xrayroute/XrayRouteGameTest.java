package io.github.heliochrome.xrayroute;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heliochrome.xrayroute.core.HazardDetector;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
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
		context.setScreen(() -> new BlockListScreen(null));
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
				mod -> mod.route().legs().get(0).ore() == OreType.DIAMOND
						&& mod.route().legs().get(0).vein().contains(DIAMOND));
		context.waitTicks(5);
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
		BlockListScreen picker = context.computeOnClient(client -> new BlockListScreen(null));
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
