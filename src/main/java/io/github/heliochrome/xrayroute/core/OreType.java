package io.github.heliochrome.xrayroute.core;

public enum OreType implements Goal {
	COAL(0xFFA0A0A0),
	COPPER(0xFFE07850),
	IRON(0xFFD8AF93),
	GOLD(0xFFFFD83D),
	REDSTONE(0xFFFF2020),
	LAPIS(0xFF2F55E8),
	DIAMOND(0xFF4AEDD9),
	EMERALD(0xFF17DD62),
	QUARTZ(0xFFF0E8E0),
	ANCIENT_DEBRIS(0xFFB05A3C);

	/** ARGB outline color. */
	public final int color;

	OreType(int color) {
		this.color = color;
	}

	/** The block that represents this ore in menus. */
	public String blockId() {
		return switch (this) {
			case QUARTZ -> "nether_quartz_ore";
			case ANCIENT_DEBRIS -> "ancient_debris";
			default -> name().toLowerCase(java.util.Locale.ROOT) + "_ore";
		};
	}

	public String translationKey() {
		return "xray-route.ore." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
