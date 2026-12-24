package io.github.heliochrome.xrayroute.core;

import static io.github.heliochrome.xrayroute.core.TestWorld.ORIGIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HazardDetectorTest {
	private static List<HazardDetector.Hazard> ahead(Snapshot s, boolean down) {
		return HazardDetector.find(s, ORIGIN, 1, 0, 4, 3, down);
	}

	@Test
	void solidRockIsSafe() {
		assertTrue(ahead(TestWorld.stone(), true).isEmpty());
	}

	@Test
	void findsDropHiddenBehindStone() {
		Snapshot s = TestWorld.stone();
		TestWorld.fill(s, 3, -5, 0, 3, -1, 0, Cell.AIR);
		assertEquals(List.of(new HazardDetector.Hazard(new Pos(3, 0, 0), HazardDetector.Type.DROP)), ahead(s, false));
	}

	@Test
	void shallowStepIsNotADrop() {
		Snapshot s = TestWorld.stone();
		TestWorld.fill(s, 3, -2, 0, 3, -1, 0, Cell.AIR);
		assertTrue(ahead(s, false).isEmpty());
	}

	@Test
	void findsLavaAtHeadHeightAndUnderAir() {
		Snapshot s = TestWorld.stone();
		s.set(new Pos(2, 1, 1), Cell.LAVA);
		s.set(new Pos(4, -1, 0), Cell.AIR);
		s.set(new Pos(4, -2, 0), Cell.LAVA);
		assertEquals(2, ahead(s, false).stream().filter(h -> h.type() == HazardDetector.Type.LAVA).count());
	}

	@Test
	void checksUnderTheStandingBlockWhenLookingDown() {
		Snapshot s = TestWorld.stone();
		TestWorld.fill(s, 0, -6, 0, 0, -2, 0, Cell.AIR);
		assertTrue(ahead(s, false).isEmpty());
		assertEquals(1, ahead(s, true).size());
	}
}
