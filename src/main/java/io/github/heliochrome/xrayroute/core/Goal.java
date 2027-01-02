package io.github.heliochrome.xrayroute.core;

/** A kind of block that a route can lead to. Touching blocks with equal goals form one vein. */
public interface Goal {
	/** True for blocks that are visited, such as chests; others are done once they are mined. */
	default boolean doneOnArrival() {
		return false;
	}
}
