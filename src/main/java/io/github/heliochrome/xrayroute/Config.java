package io.github.heliochrome.xrayroute;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.heliochrome.xrayroute.core.OreType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Settings stored in config/xray-route.json. */
public final class Config {
	private static final Logger LOG = LoggerFactory.getLogger("xray-route");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("xray-route.json");

	public static final int[] RADII = {16, 32, 48, 64};
	public static final int[] DROP_DEPTHS = {2, 3, 4, 6, 10};
	public static final int[] VEIN_LIMITS = {5, 10, 20, 40};

	public Set<OreType> ores = EnumSet.of(OreType.DIAMOND, OreType.IRON, OreType.GOLD, OreType.ANCIENT_DEBRIS);
	public int radius = 32;
	public boolean hazardWarning = true;
	public int dropDepth = 3;
	public int maxVeins = 10;
	/** Extra block ids to outline, such as "minecraft:chest". */
	public Set<String> blocks = new LinkedHashSet<>();
	public boolean espPlayers = true;
	public boolean espHostile = true;
	public boolean espPassive = false;

	public static Config load() {
		if (Files.exists(FILE)) {
			try {
				Config config = GSON.fromJson(Files.readString(FILE), Config.class);
				if (config != null) {
					config.sanitize();
					return config;
				}
			} catch (IOException | RuntimeException e) {
				LOG.warn("Could not read {}, using defaults", FILE, e);
			}
		}
		return new Config();
	}

	private void sanitize() {
		if (ores == null) {
			ores = EnumSet.noneOf(OreType.class);
		}
		// Gson turns unknown enum names into null.
		ores.remove(null);
		if (blocks == null) {
			blocks = new LinkedHashSet<>();
		}
		blocks.remove(null);
		radius = Math.clamp(radius, 8, 64);
		dropDepth = Math.clamp(dropDepth, 2, 32);
		maxVeins = Math.clamp(maxVeins, 1, 100);
	}

	public void save() {
		try {
			Files.writeString(FILE, GSON.toJson(this));
		} catch (IOException e) {
			LOG.warn("Could not write {}", FILE, e);
		}
	}

	/** The next preset after {@code current}, wrapping around. */
	public static int next(int[] presets, int current) {
		for (int value : presets) {
			if (value > current) {
				return value;
			}
		}
		return presets[0];
	}
}
