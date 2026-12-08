package dev.isnom.starlight.identity;

import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerRecords {
	private PlayerRecords() {
	}

	public static int migrateInto(MinecraftServer server, UUID id, String name) {
		if (id == null || name == null || name.isBlank()) {
			return 0;
		}
		StarlightSavedData data = StarlightSavedData.get(server);
		data.rememberName(id, name);
		List<UUID> absorb = new ArrayList<>();
		for (Map.Entry<UUID, StoredPlayer> entry : data.players().entrySet()) {
			if (id.equals(entry.getKey())) {
				continue;
			}
			String other = entry.getValue().name;
			if (other == null || other.isBlank()) {
				continue;
			}
			boolean sameName = other.equalsIgnoreCase(name);
			boolean alike = PlayerIdentity.looksAlike(other, name);
			if (!sameName && !alike) {
				continue;
			}
			if (isLiveAccount(server, entry.getKey())) {
				if (alike) {
					StarlightCore.LOGGER.warn(
						"{} se parece a {} ({}), pero ese UUID también es una cuenta conocida. No se fusionan. Usa /prank migrar si son el mismo jugador.",
						name,
						other,
						PlayerIdentity.distinction(other)
					);
				}
				continue;
			}
			absorb.add(entry.getKey());
		}
		int merged = 0;
		for (UUID sourceId : absorb) {
			StoredPlayer source = data.players().get(sourceId);
			String sourceName = source == null ? sourceId.toString() : source.name;
			if (data.absorb(id, sourceId, name)) {
				merged++;
				StarlightCore.LOGGER.info("Registro legado de {} fusionado en {} ({}).", sourceName, name, id);
			}
		}
		return merged;
	}

	public static void refresh(MinecraftServer server, UUID id) {
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		if (online != null) {
			DisplayTeams.refresh(online);
			return;
		}
		StoredPlayer stored = StarlightSavedData.get(server).players().get(id);
		String name = stored == null ? "" : stored.name;
		if (name != null && !name.isBlank()) {
			DisplayTeams.sync(server, id, name);
		}
	}

	private static boolean isLiveAccount(MinecraftServer server, UUID id) {
		return PlayerIdentity.isInProfileCache(server, id);
	}
}
