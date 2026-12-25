package io.github.heliochrome.xrayroute.core;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Filters and ranks the block picker entries. */
public final class BlockSearch {
	/** {@code name} is the name shown in the current game language. */
	public record Entry(String id, String name) {
	}

	private BlockSearch() {
	}

	/** Entries matching every word of the query, best first. A blank query returns all of them. */
	public static List<Entry> search(List<Entry> entries, String query) {
		String text = query.trim().toLowerCase(Locale.ROOT);
		if (text.isEmpty()) {
			return entries;
		}
		// A full id such as "minecraft:stone" is matched against the full id.
		boolean namespaced = text.contains(":");
		String[] words = text.split("[\\s_]+");
		return entries.stream()
				.filter(e -> matches(e, words, namespaced))
				.sorted(Comparator.<Entry>comparingInt(e -> rank(e, text, namespaced))
						.thenComparingInt(e -> e.id().length())
						.thenComparing(Entry::id))
				.toList();
	}

	private static String path(Entry entry, boolean namespaced) {
		return namespaced ? entry.id() : entry.id().substring(entry.id().indexOf(':') + 1);
	}

	private static boolean matches(Entry entry, String[] words, boolean namespaced) {
		String path = path(entry, namespaced);
		String name = entry.name().toLowerCase(Locale.ROOT);
		for (String word : words) {
			if (!path.contains(word) && !name.contains(word)) {
				return false;
			}
		}
		return true;
	}

	private static int rank(Entry entry, String text, boolean namespaced) {
		String path = path(entry, namespaced);
		String name = entry.name().toLowerCase(Locale.ROOT);
		String asId = text.replace(' ', '_');
		if (path.equals(asId) || name.equals(text)) {
			return 0;
		}
		return path.startsWith(asId) || name.startsWith(text) ? 1 : 2;
	}
}
