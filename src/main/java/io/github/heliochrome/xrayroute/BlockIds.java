package io.github.heliochrome.xrayroute;

import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/** Conversions for the user's custom block list. */
final class BlockIds {
	private BlockIds() {
	}

	/** The block for an id such as "chest" or "minecraft:chest". Air cannot be searched for. */
	static Optional<Block> parse(String text) {
		Identifier id = Identifier.tryParse(text.trim());
		if (id == null) {
			return Optional.empty();
		}
		return BuiltInRegistries.BLOCK.getOptional(id).filter(block -> !block.defaultBlockState().isAir());
	}

	static String id(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).toString();
	}

	static Set<Block> resolve(Collection<String> ids) {
		Set<Block> blocks = new HashSet<>();
		ids.forEach(id -> parse(id).ifPresent(blocks::add));
		return blocks;
	}

	/** The first block id starting with the typed text, with or without the namespace. */
	static Optional<String> complete(String typed) {
		if (typed.isEmpty()) {
			return Optional.empty();
		}
		return BuiltInRegistries.BLOCK.keySet().stream()
				.map(Identifier::toString)
				.filter(id -> id.startsWith(typed) || id.startsWith("minecraft:" + typed))
				.min(java.util.Comparator.comparingInt(String::length).thenComparing(id -> id));
	}

	/** A bright outline color that stays the same for a block. */
	static int color(Block block) {
		float hue = Math.floorMod(id(block).hashCode(), 360) / 360f;
		return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.55f, 1f);
	}
}
