package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.compat.Compat;
import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.RoutePlanner;
import io.github.heliochrome.xrayroute.core.RouteTracker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Status in the top left corner: what is on, how much ore is in range, and the next vein. */
final class Hud {
	private static final int LEFT = 4;
	private static final int TOP = 4;
	private static final int LINE = 18;
	private static final int ICON = 16;
	private static final int ON_COLOR = 0xFF55FF55;
	private static final int ESP_COLOR = 0xFF55FFFF;
	private static final int TEXT_COLOR = 0xFFFFFFFF;

	private record OreCount(ItemStack icon, String count) {
	}

	private boolean xray;
	private boolean esp;
	private List<OreCount> ores = List.of();
	private Component route;

	Hud() {
		Compat.registerHud(Identifier.fromNamespaceAndPath("xray-route", "status"), this::draw);
	}

	/** Text of the route line, or null without a route. */
	Component routeText() {
		return route;
	}

	void setOres(Map<OreType, Integer> counts) {
		List<OreCount> list = new ArrayList<>();
		counts.forEach((ore, count) -> list.add(new OreCount(
				new ItemStack(BlockIds.parse(ore.blockId()).orElseThrow()), Integer.toString(count))));
		ores = list;
	}

	void update(boolean xrayOn, boolean espOn, LiveGrid live, RouteTracker tracker, Vec3 eye) {
		xray = xrayOn;
		esp = espOn;
		route = xrayOn && !tracker.isFinished() ? routeLine(live, tracker, eye) : null;
	}

	private static Component routeLine(LiveGrid live, RouteTracker tracker, Vec3 eye) {
		RoutePlanner.Leg leg = tracker.legs().get(0);
		List<Pos> left = leg.vein().stream().filter(p -> live.at(p) == Cell.of(leg.ore())).toList();
		return Component.translatable("xray-route.hud.route",
				left.isEmpty() ? Component.translatable(leg.ore().translationKey()) : Overlay.describe(leg.ore(), left, eye),
				tracker.legs().size());
	}

	private void draw(Compat.Painter painter) {
		Minecraft client = Minecraft.getInstance();
		if (!XrayRouteClient.config().hud || client.level == null || client.debugEntries.isOverlayVisible()) {
			return;
		}
		Font font = client.font;
		int x = LEFT;
		if (xray) {
			x = text(painter, font, Component.translatable("xray-route.hud.xray"), x, ON_COLOR);
		}
		if (esp) {
			x = text(painter, font, Component.translatable("xray-route.hud.esp"), x, ESP_COLOR);
		}
		if (!xray) {
			return;
		}
		for (OreCount ore : ores) {
			painter.item(ore.icon(), x, TOP);
			painter.text(font, Component.literal(ore.count()), x + ICON + 1, TOP + 4, TEXT_COLOR);
			x += ICON + font.width(ore.count()) + 6;
		}
		if (route != null) {
			painter.text(font, route, LEFT, TOP + LINE, TEXT_COLOR);
		}
	}

	private static int text(Compat.Painter painter, Font font, Component text, int x, int color) {
		painter.text(font, text, x, TOP + 4, color);
		return x + font.width(text) + 6;
	}
}
