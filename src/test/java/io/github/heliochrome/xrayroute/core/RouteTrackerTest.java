package io.github.heliochrome.xrayroute.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RouteTrackerTest {
	private static final Pos FIRST_ORE = new Pos(4, 0, 0);
	private static final Pos SECOND_ORE = new Pos(3, 0, 3);

	private final RouteTracker tracker = new RouteTracker(List.of(
			new RoutePlanner.Leg(List.of(new Pos(0, 0, 0), new Pos(1, 0, 0), new Pos(2, 0, 0), new Pos(3, 0, 0)),
					List.of(FIRST_ORE), OreType.IRON),
			new RoutePlanner.Leg(List.of(new Pos(3, 0, 0), new Pos(3, 0, 1), new Pos(3, 0, 2)),
					List.of(SECOND_ORE), OreType.COAL)));

	@Test
	void pathShrinksAsThePlayerWalks() {
		tracker.update(new Pos(2, 0, 0), (p, ore) -> true);
		assertEquals(List.of(new Pos(2, 0, 0), new Pos(3, 0, 0)), tracker.pathAhead());
	}

	@Test
	void continuesWithTheNextVeinOnceMined() {
		tracker.update(new Pos(3, 0, 0), (p, ore) -> !p.equals(FIRST_ORE));
		assertEquals(OreType.COAL, tracker.legs().get(0).ore());
		assertEquals(3, tracker.pathAhead().size());
		tracker.update(new Pos(3, 0, 2), (p, ore) -> false);
		assertTrue(tracker.isFinished());
		assertFalse(tracker.hasStrayed(new Pos(99, 0, 0), 5));
	}

	@Test
	void skippingHeadsForTheNextVein() {
		tracker.update(new Pos(2, 0, 0), (p, ore) -> true);
		tracker.skip();
		assertEquals(OreType.COAL, tracker.legs().get(0).ore());
		assertEquals(3, tracker.pathAhead().size());
	}

	@Test
	void noticesWhenThePlayerLeavesTheRoute() {
		Pos near = new Pos(1, 0, 4);
		tracker.update(near, (p, ore) -> true);
		assertFalse(tracker.hasStrayed(near, 5));
		Pos far = new Pos(-9, 0, 0);
		tracker.update(far, (p, ore) -> true);
		assertTrue(tracker.hasStrayed(far, 5));
	}
}
