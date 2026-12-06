package dev.isnom.starlight.pvp;

import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.prank.PrankLevels;
import net.minecraft.server.MinecraftServer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PvpToggle {
	public enum Result {
		OK,
		NEEDS_LEVEL,
		COOLDOWN,
		COMBAT
	}

	private static final Map<UUID, Long> LAST_TOGGLE = new HashMap<>();

	private PvpToggle() {
	}

	public static Result trySet(MinecraftServer server, UUID id, String name, boolean enabled, boolean bypassCooldowns) {
		StarlightSavedData data = StarlightSavedData.get(server);
		if (PrankLevels.SIN_PRANKS.equals(data.level(id))) {
			data.setPvpPlus(id, name, false);
			return Result.NEEDS_LEVEL;
		}
		if (!bypassCooldowns) {
			if (!enabled && PvpGuard.combatRemainingMillis(id) > 0L) {
				return Result.COMBAT;
			}
			if (cooldownRemainingMillis(id) > 0L) {
				return Result.COOLDOWN;
			}
		}
		data.setPvpPlus(id, name, enabled);
		if (!bypassCooldowns) {
			LAST_TOGGLE.put(id, System.currentTimeMillis());
		}
		return Result.OK;
	}

	public static long cooldownRemainingMillis(UUID id) {
		Long toggledAt = LAST_TOGGLE.get(id);
		if (toggledAt == null) {
			return 0L;
		}
		long window = StarlightConfig.get().pvpToggleCooldownSeconds() * 1000L;
		return Math.max(0L, window - (System.currentTimeMillis() - toggledAt));
	}
}
