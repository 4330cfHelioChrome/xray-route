package io.github.heliochrome.xrayroute;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Decides which entities get the glow outline; the mixins ask this every frame. */
public final class EntityEsp {
	private static final int PLAYER_COLOR = 0x55FFFF;
	private static final int HOSTILE_COLOR = 0xFF5555;
	private static final int PASSIVE_COLOR = 0x55FF55;
	private static final int NONE = -1;

	private static boolean enabled;

	private EntityEsp() {
	}

	static boolean isEnabled() {
		return enabled;
	}

	static void setEnabled(boolean on) {
		enabled = on;
	}

	/** RGB outline color, or -1 to leave the entity as vanilla draws it. */
	public static int color(Entity entity) {
		if (!enabled || entity == Minecraft.getInstance().player) {
			return NONE;
		}
		Config config = XrayRouteClient.config();
		if (entity instanceof Player) {
			return config.espPlayers ? PLAYER_COLOR : NONE;
		}
		if (entity instanceof Enemy) {
			return config.espHostile ? HOSTILE_COLOR : NONE;
		}
		if (entity instanceof Mob) {
			return config.espPassive ? PASSIVE_COLOR : NONE;
		}
		return NONE;
	}
}
