package io.github.heliochrome.xrayroute.core;

import static io.github.heliochrome.xrayroute.core.TestWorld.ORIGIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoutePlannerTest {
	private static final byte IRON = Cell.of(OreType.IRON);

	private static List<RoutePlanner.Leg> plan(Snapshot s) {
		return RoutePlanner.plan(s, ORIGIN, Set.of(OreType.IRON), 10);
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
				() -> assertEquals(40, RoutePlanner.plan(s, ORIGIN, Set.of(OreType.IRON), 40).size()));
	}
}
