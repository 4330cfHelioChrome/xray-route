package io.github.heliochrome.xrayroute.core;

import static io.github.heliochrome.xrayroute.core.TestWorld.ORIGIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoutePlannerTest {
	private static final byte IRON = Cell.of(OreType.IRON);

	private static List<RoutePlanner.Leg> plan(Snapshot s) {
		return plan(s, 10);
	}

	/** Plans to all iron. */
	private static List<RoutePlanner.Leg> plan(Snapshot s, int maxVeins) {
		for (int i = 0; i < s.volume(); i++) {
			if (s.get(i) == IRON) {
				s.setGoal(i, OreType.IRON);
			}
		}
		return RoutePlanner.plan(s, ORIGIN, maxVeins);
	}

	private static Pos end(RoutePlanner.Leg leg) {
		return leg.path().get(leg.path().size() - 1);
	}

	@Test
	void walksUntilTheOreIsAdjacent() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(5, 0, 0), IRON);
		List<RoutePlanner.Leg> legs = plan(s);
		assertEquals(1, legs.size());
		assertEquals(new Pos(4, 0, 0), end(legs.get(0)));
		assertEquals(5, legs.get(0).path().size());
	}

	@Test
	void ignoresUnselectedOres() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(3, 0, 0), Cell.of(OreType.COAL));
		assertTrue(plan(s).isEmpty());
	}

	@Test
	void leadsNextToBlocksThatCannotBeMined() {
		Snapshot s = TestWorld.stone();
		Pos frame = new Pos(5, 0, 0);
		s.set(frame, Cell.UNBREAKABLE);
		s.setGoal(s.index(5, 0, 0), OreType.COAL);
		List<RoutePlanner.Leg> legs = RoutePlanner.plan(s, ORIGIN, 10);
		assertEquals(new Pos(4, 0, 0), end(legs.get(0)));
		s.clearGoal(frame);
		assertTrue(RoutePlanner.plan(s, ORIGIN, 10).isEmpty());
	}

	@Test
	void splitsHugeVeins() {
		Snapshot s = TestWorld.stone();
		for (int i = 0; i < s.volume(); i++) {
			if (s.get(i) == Cell.SOLID) {
				s.setGoal(i, OreType.COAL);
			}
		}
		List<RoutePlanner.Leg> legs = RoutePlanner.plan(s, ORIGIN, 10);
		assertFalse(legs.isEmpty());
		assertTrue(legs.stream().allMatch(leg -> leg.vein().size() <= 128));
	}

	@Test
	void prefersTheBigVeinOverASlightlyCloserSingleBlock() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(-4, 0, 0), IRON);
		TestWorld.fill(s, 5, 0, -1, 6, 1, 1, IRON);
		List<RoutePlanner.Leg> legs = plan(s);
		assertEquals(2, legs.size());
		assertEquals(12, legs.get(0).vein().size());
		assertEquals(1, legs.get(1).vein().size());
	}

	@Test
	void climbsStairsToHigherOre() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(4, 4, 0), IRON);
		List<Pos> path = plan(s).get(0).path();
		for (int i = 1; i < path.size(); i++) {
			Pos a = path.get(i - 1);
			Pos b = path.get(i);
			assertEquals(1, Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()));
			assertTrue(Math.abs(a.y() - b.y()) <= 1);
		}
		assertTrue(path.get(path.size() - 1).y() >= 2);
	}

	@Test
	void neverDigsNextToLava() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(6, 0, 0), IRON);
		s.set(new Pos(3, 0, 0), Cell.LAVA);
		for (Pos p : plan(s).get(0).path()) {
			int distance = Math.abs(p.x() - 3) + Math.abs(p.y()) + Math.abs(p.z());
			assertTrue(distance > 1, p.toString());
		}
	}

	@Test
	void skipsOreTouchingLava() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(5, 0, 0), IRON);
		s.set(new Pos(6, 0, 0), Cell.LAVA);
		assertTrue(plan(s).isEmpty());
	}

	@Test
	void doesNotCrossADrop() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(5, 0, 0), IRON);
		TestWorld.fill(s, 2, -8, -8, 2, -1, 8, Cell.AIR);
		TestWorld.fill(s, 2, 0, -8, 2, 8, 8, Cell.AIR);
		assertTrue(plan(s).isEmpty());
	}

	@Test
	void doesNotModifyTheInput() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(5, 0, 0), IRON);
		assertFalse(plan(s).isEmpty());
		assertEquals(IRON, s.at(new Pos(5, 0, 0)));
		assertEquals(Cell.SOLID, s.at(new Pos(2, 0, 0)));
	}

	@Test
	void goesAroundGravelStacks() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(6, 0, 0), IRON);
		TestWorld.fill(s, 3, 1, 0, 3, 6, 0, Cell.FALLING);
		assertFalse(plan(s).get(0).path().contains(new Pos(3, 0, 0)));
	}

	@Test
	void everyStepHasAFloor() {
		Snapshot s = TestWorld.stone();
		java.util.Random random = new java.util.Random(7);
		for (int i = 0; i < 600; i++) {
			Pos p = new Pos(random.nextInt(15) - 7, random.nextInt(15) - 7, random.nextInt(15) - 7);
			s.set(p, random.nextInt(4) == 0 ? IRON : Cell.AIR);
		}
		s.set(ORIGIN, Cell.AIR);
		List<RoutePlanner.Leg> legs = plan(s);
		assertTrue(legs.size() > 3);
		for (Pos p : legs.get(0).path().subList(1, legs.get(0).path().size())) {
			assertTrue(Cell.supports(s.at(p.down())), p.toString());
		}
	}

	@Test
	void largestRadiusPlansQuickly() {
		Snapshot s = new Snapshot(ORIGIN, 64);
		TestWorld.fill(s, -64, -64, -64, 64, 64, 64, Cell.SOLID);
		java.util.Random random = new java.util.Random(1);
		for (int i = 0; i < 500; i++) {
			s.set(new Pos(random.nextInt(127) - 63, random.nextInt(127) - 63, random.nextInt(127) - 63), IRON);
		}
		org.junit.jupiter.api.Assertions.assertTimeout(java.time.Duration.ofSeconds(5),
				() -> assertEquals(40, plan(s, 40).size()));
	}

	/** Digs along the route like a player would and checks that every step can be stood on. */
	private static void assertWalkable(Snapshot s, List<RoutePlanner.Leg> legs) {
		for (RoutePlanner.Leg leg : legs) {
			Pos previous = null;
			for (Pos p : leg.path()) {
				if (previous != null) {
					assertTrue(Cell.supports(s.at(p.down())), "no floor at " + p + " in " + leg.path());
					s.set(p, Cell.AIR);
					s.set(p.up(), Cell.AIR);
					if (p.y() > previous.y()) {
						s.set(previous.add(0, 2, 0), Cell.AIR);
					} else if (p.y() < previous.y()) {
						s.set(p.add(0, 2, 0), Cell.AIR);
					}
				}
				previous = p;
			}
			leg.vein().forEach(p -> s.set(p, Cell.AIR));
		}
	}

	@Test
	void climbsToOreStraightAboveWithoutDiggingAwayItsOwnSteps() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(0, 7, 0), IRON);
		List<RoutePlanner.Leg> legs = plan(s);
		assertEquals(1, legs.size());
		assertWalkable(s, legs);
	}

	@Test
	void descendsToOreStraightBelow() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(0, -7, 0), IRON);
		List<RoutePlanner.Leg> legs = plan(s);
		assertEquals(1, legs.size());
		assertWalkable(s, legs);
	}

	@Test
	void longRoutesUpAndDownStayWalkable() {
		for (int seed = 0; seed < 40; seed++) {
			Snapshot s = new Snapshot(ORIGIN, 16);
			TestWorld.fill(s, -16, -16, -16, 16, 16, 16, Cell.SOLID);
			TestWorld.fill(s, 0, 0, 0, 0, 1, 0, Cell.AIR);
			java.util.Random random = new java.util.Random(seed);
			for (int i = 0; i < 12; i++) {
				s.set(new Pos(random.nextInt(9) - 4, random.nextInt(29) - 14, random.nextInt(9) - 4), IRON);
			}
			List<RoutePlanner.Leg> legs = plan(s);
			assertTrue(legs.size() >= 5, "seed " + seed);
			assertWalkable(s, legs);
		}
	}

	@Test
	void prefersOreOnTheSameLevel() {
		Snapshot s = TestWorld.stone();
		TestWorld.fill(s, -7, 0, -7, 7, 7, 7, Cell.AIR);
		for (int i = 1; i <= 5; i++) {
			TestWorld.fill(s, -i, 0, 0, -i, i - 1, 0, Cell.SOLID); // stairs up
		}
		s.set(new Pos(-6, 5, 0), IRON);
		s.set(new Pos(7, 0, 0), IRON); // one step further, but level
		assertEquals(new Pos(7, 0, 0), plan(s).get(0).vein().get(0));
	}

	@Test
	void startsOnTheGroundWhenPlannedInMidAir() {
		Snapshot s = TestWorld.stone();
		TestWorld.fill(s, 0, -3, 0, 0, 1, 0, Cell.AIR);
		s.set(new Pos(4, -3, 0), IRON);
		List<RoutePlanner.Leg> legs = plan(s);
		assertEquals(new Pos(0, -3, 0), legs.get(0).path().get(0));
	}
}
