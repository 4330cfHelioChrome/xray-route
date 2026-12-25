package io.github.heliochrome.xrayroute.core;

/** Block categories the logic cares about. Values from {@link #ORE} upward are ores. */
public final class Cell {
	public static final byte AIR = 0;
	public static final byte SOLID = 1;
	public static final byte LAVA = 2;
	public static final byte WATER = 3;
	public static final byte UNBREAKABLE = 4;
	/** Gravel, sand and other blocks that fall when the block below is mined. */
	public static final byte FALLING = 5;
	public static final byte ORE = 6;

	private Cell() {
	}

	public static byte of(OreType ore) {
		return (byte) (ORE + ore.ordinal());
	}

	public static boolean isOre(byte cell) {
		return cell >= ORE;
	}

	public static OreType oreOf(byte cell) {
		return OreType.values()[cell - ORE];
	}

	public static boolean supports(byte cell) {
		return cell == SOLID || cell == UNBREAKABLE || cell == FALLING || isOre(cell);
	}
}
