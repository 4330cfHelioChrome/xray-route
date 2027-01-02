package io.github.heliochrome.xrayroute;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.heliochrome.xrayroute.core.OreType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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

	static final int MIN_RADIUS = 8;
	static final int MAX_RADIUS = 64;
	static final int MIN_DROP = 2;
	static final int MAX_DROP = 16;
	static final int MAX_VEINS = 40;

	public Set<OreType> ores = EnumSet.of(OreType.DIAMOND, OreType.IRON, OreType.GOLD, OreType.ANCIENT_DEBRIS);
	/** When false, the route leads to whatever is shown and the two route sets are not used. */
	public boolean separateRoute = false;
	public Set<OreType> routeOres = EnumSet.noneOf(OreType.class);
	public Set<String> routeBlocks = new LinkedHashSet<>();
	public int radius = 32;
	public boolean hazardWarning = true;
	public boolean hazardSound = true;
	public int dropDepth = 3;
	public int maxVeins = 10;
	/** Plan again when the player walks away from the route. */
	public boolean autoReroute = true;
	/** Plan the next route when one is finished. */
	public boolean autoContinue = true;
	public boolean hud = true;
	public boolean toolWarning = true;
	/** Start the game with X-ray and entity ESP as they were left. */
	public boolean rememberState = false;
	public boolean xrayOn = false;
	public boolean espOn = false;
	/** Extra block ids to outline, such as "minecraft:chest". */
	public Set<String> blocks = new LinkedHashSet<>();
	public boolean espPlayers = true;
	public boolean espHostile = true;
	public boolean espPassive = false;

	Set<OreType> goalOres() {
		return separateRoute ? routeOres : ores;
	}

	Set<String> goalBlocks() {
		return separateRoute ? routeBlocks : blocks;
	}

	/** Gives the route its own goals, which start as a copy of what is shown. */
	void separateRoute() {
		if (!separateRoute) {
			separateRoute = true;
			routeOres = ores.isEmpty() ? EnumSet.noneOf(OreType.class) : EnumSet.copyOf(ores);
			routeBlocks = new LinkedHashSet<>(blocks);
		}
	}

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
		if (routeOres == null) {
			routeOres = EnumSet.noneOf(OreType.class);
		}
		routeOres.remove(null);
		if (routeBlocks == null) {
			routeBlocks = new LinkedHashSet<>();
		}
		routeBlocks.remove(null);
		radius = Math.clamp(radius, MIN_RADIUS, MAX_RADIUS);
		dropDepth = Math.clamp(dropDepth, MIN_DROP, MAX_DROP);
		maxVeins = Math.clamp(maxVeins, 1, MAX_VEINS);
	}

	public void save() {
		try {
			// Replace the file in one step, so a crash while writing cannot leave half a file.
			Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			Files.writeString(temporary, GSON.toJson(this));
			Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOG.warn("Could not write {}", FILE, e);
		}
	}
}
