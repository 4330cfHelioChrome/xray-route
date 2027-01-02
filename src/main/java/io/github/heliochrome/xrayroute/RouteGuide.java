package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.RoutePlanner;
import io.github.heliochrome.xrayroute.core.RouteTracker;
import io.github.heliochrome.xrayroute.core.Snapshot;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Life cycle of the mining route: request, plan in the background, follow, re-plan, finish. */
final class RouteGuide {
	private static final Logger LOG = LoggerFactory.getLogger("xray-route");
	private static final int STRAY_LIMIT = 8;
	private static final int REPLAN_COOLDOWN_TICKS = 100;

	private final Consumer<Component> messages;
	private RouteTracker route = new RouteTracker(List.of());
	/** Waiting for a fresh scan to plan from. */
	private boolean waitingForScan;
	private boolean replanning;
	/** Ore the player does not want; remembered until the route is cleared. */
	private final Set<Pos> skipped = new HashSet<>();
	private CompletableFuture<List<RoutePlanner.Leg>> planning;
	private int cooldown;

	RouteGuide(Consumer<Component> messages) {
		this.messages = messages;
	}

	void clear() {
		route = new RouteTracker(List.of());
		waitingForScan = false;
		planning = null; // a running calculation is ignored when it completes
		skipped.clear();
	}

	/** Whether there is a route, or one is on its way. */
	boolean isActive() {
		return !route.isFinished() || waitingForScan || planning != null;
	}

	boolean isPlanning() {
		return waitingForScan || planning != null;
	}

	List<RoutePlanner.Leg> legs() {
		return route.legs();
	}

	RouteTracker tracker() {
		return route;
	}

	/** Leaves out the next vein. Returns false when there is none; otherwise a new scan should start. */
	boolean skip() {
		if (route.isFinished()) {
			return false;
		}
		skipped.addAll(route.legs().get(0).vein());
		route.skip();
		planning = null; // it may still contain the skipped vein
		waitingForScan = true;
		replanning = true;
		return true;
	}

	void request() {
		skipped.clear();
		waitingForScan = true;
		replanning = false;
		messages.accept(Component.translatable("xray-route.route.planning"));
	}

	void onScan(Snapshot snapshot, Set<OreType> ores, int maxVeins) {
		if (!waitingForScan) {
			return;
		}
		waitingForScan = false;
		skipped.forEach(pos -> snapshot.set(pos, Cell.SOLID));
		Set<OreType> wanted = Set.copyOf(ores);
		planning = CompletableFuture.supplyAsync(() -> RoutePlanner.plan(snapshot, snapshot.center, wanted, maxVeins));
	}

	/** Returns true when a new scan should start right away to plan another route. */
	boolean tick(LiveGrid live, Pos feet, boolean autoReroute, boolean autoContinue) {
		finishPlanning();
		cooldown--;
		if (route.isFinished()) {
			return false;
		}
		route.update(feet, (pos, ore) -> isPresent(live, pos, ore));
		if (route.isFinished()) {
			messages.accept(Component.translatable(
					autoContinue ? "xray-route.route.continuing" : "xray-route.route.finished"));
			waitingForScan = autoContinue;
			replanning = false;
			return autoContinue;
		}
		if (autoReroute && cooldown <= 0 && !waitingForScan && planning == null && route.hasStrayed(feet, STRAY_LIMIT)) {
			cooldown = REPLAN_COOLDOWN_TICKS;
			waitingForScan = true;
			replanning = true;
			return true;
		}
		return false;
	}

	private static boolean isPresent(LiveGrid live, Pos pos, OreType ore) {
		BlockState state = live.state(pos.x(), pos.y(), pos.z());
		// Ore in an unloaded chunk has not been mined, the player is just far away.
		return state == null || Blocks.classify(live.level(), state) == Cell.of(ore);
	}

	private void finishPlanning() {
		if (planning == null || !planning.isDone()) {
			return;
		}
		List<RoutePlanner.Leg> legs;
		try {
			legs = planning.join();
		} catch (RuntimeException e) {
			LOG.error("Route planning failed", e);
			legs = List.of();
		}
		planning = null;
		if (legs.isEmpty()) {
			// After straying out of range, the old route is still the best one known.
			if (!replanning || route.isFinished()) {
				messages.accept(Component.translatable("xray-route.route.none"));
			}
			return;
		}
		route = new RouteTracker(legs);
		int blocks = legs.stream().mapToInt(leg -> leg.vein().size()).sum();
		messages.accept(Component.translatable(replanning ? "xray-route.route.updated" : "xray-route.route.ready",
				legs.size(), blocks));
	}
}
