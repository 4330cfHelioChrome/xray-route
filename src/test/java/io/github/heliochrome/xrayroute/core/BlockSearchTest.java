package io.github.heliochrome.xrayroute.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class BlockSearchTest {
	private static final List<BlockSearch.Entry> ENTRIES = List.of(
			new BlockSearch.Entry("minecraft:trapped_chest", "Trapped Chest"),
			new BlockSearch.Entry("minecraft:ender_chest", "Ender Chest"),
			new BlockSearch.Entry("minecraft:chest", "Chest"),
			new BlockSearch.Entry("minecraft:stone", "Stone"),
			new BlockSearch.Entry("mod:crate", "\uC0C1\uC790"));

	private static List<String> find(String query) {
		return BlockSearch.search(ENTRIES, query).stream().map(BlockSearch.Entry::id).toList();
	}

	@Test
	void exactMatchComesFirstThenShorterIds() {
		assertEquals(List.of("minecraft:chest", "minecraft:ender_chest", "minecraft:trapped_chest"), find("chest"));
	}

	@Test
	void everyWordMustMatchInAnyOrder() {
		assertEquals(List.of("minecraft:ender_chest"), find("Chest end"));
	}

	@Test
	void matchesTheDisplayedName() {
		assertEquals(List.of("mod:crate"), find("\uC0C1\uC790"));
	}

	@Test
	void namespaceAloneDoesNotMatchEverything() {
		assertEquals(List.of(), find("mine"));
		assertEquals(List.of("minecraft:stone"), find("minecraft:stone"));
	}

	@Test
	void blankQueryKeepsTheOrder() {
		assertEquals(ENTRIES, BlockSearch.search(ENTRIES, "  "));
	}
}
