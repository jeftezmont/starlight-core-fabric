package dev.isnom.starlight.data;

import com.mojang.serialization.Codec;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.prank.PrankLevels;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class StarlightSavedData extends SavedData {
	public static final SavedDataType<StarlightSavedData> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath(StarlightCore.MOD_ID, "players"),
		StarlightSavedData::new,
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, StoredPlayer.CODEC)
			.xmap(StarlightSavedData::new, StarlightSavedData::players)
			.fieldOf("players")
			.codec(),
		DataFixTypes.LEVEL
	);

	private final Map<UUID, StoredPlayer> players;

	public StarlightSavedData() {
		this(Map.of());
	}

	public StarlightSavedData(Map<UUID, StoredPlayer> players) {
		this.players = new HashMap<>();
		if (players != null) {
			players.forEach((id, player) -> this.players.put(id, player));
		}
	}

	public static StarlightSavedData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public Map<UUID, StoredPlayer> players() {
		return players;
	}

	public StoredPlayer getOrCreate(UUID id) {
		return players.computeIfAbsent(id, ignored -> new StoredPlayer());
	}

	public String level(UUID id) {
		StoredPlayer player = players.get(id);
		if (player == null || player.level == null || !StarlightConfig.get().levels.containsKey(player.level)) {
			return PrankLevels.SIN_PRANKS;
		}
		return player.level;
	}

	public void rememberName(UUID id, String name) {
		if (name == null || name.isBlank()) {
			return;
		}
		StoredPlayer player = getOrCreate(id);
		if (!name.equals(player.name)) {
			player.name = name;
			setDirty();
		}
	}

	public void setLevel(UUID id, String name, String level) {
		StoredPlayer player = getOrCreate(id);
		if (name != null && !name.isBlank()) {
			player.name = name;
		}
		player.level = level;
		setDirty();
	}

	public void setLogicalTeam(UUID id, String team) {
		StoredPlayer player = getOrCreate(id);
		String normalized = team == null || team.isBlank() ? null : team;
		if ((normalized == null && player.logicalTeam == null) || (normalized != null && normalized.equals(player.logicalTeam))) {
			return;
		}
		player.logicalTeam = normalized;
		setDirty();
	}

	public String logicalTeam(UUID id) {
		StoredPlayer player = players.get(id);
		return player == null ? null : player.logicalTeam;
	}

	public Optional<UUID> findByName(String name) {
		if (name == null) {
			return Optional.empty();
		}
		for (Map.Entry<UUID, StoredPlayer> entry : players.entrySet()) {
			if (name.equalsIgnoreCase(entry.getValue().name)) {
				return Optional.of(entry.getKey());
			}
		}
		return Optional.empty();
	}

	public boolean grantMedal(UUID id, String name, String medalId, Optional<Long> expiresAt) {
		StoredPlayer player = getOrCreate(id);
		if (name != null && !name.isBlank()) {
			player.name = name;
		}
		boolean replaced = false;
		for (int index = 0; index < player.medals.size(); index++) {
			if (player.medals.get(index).id().equals(medalId)) {
				player.medals.set(index, new MedalGrant(medalId, expiresAt));
				replaced = true;
				break;
			}
		}
		if (!replaced) {
			player.medals.add(new MedalGrant(medalId, expiresAt));
		}
		setDirty();
		return !replaced;
	}

	public boolean revokeMedal(UUID id, String medalId) {
		StoredPlayer player = players.get(id);
		if (player == null) {
			return false;
		}
		boolean removed = player.medals.removeIf(medal -> medal.id().equals(medalId));
		if (removed) {
			setDirty();
		}
		return removed;
	}

	public Set<UUID> purgeExpired(long now) {
		Set<UUID> changed = new HashSet<>();
		for (Map.Entry<UUID, StoredPlayer> entry : players.entrySet()) {
			boolean removed = entry.getValue().medals.removeIf(medal -> medal.expired(now));
			if (removed) {
				changed.add(entry.getKey());
			}
		}
		if (!changed.isEmpty()) {
			setDirty();
		}
		return changed;
	}

	public ListView activeMedals(UUID id, long now) {
		StoredPlayer player = players.get(id);
		if (player == null) {
			return new ListView(List.of());
		}
		return new ListView(player.medals.stream().filter(medal -> !medal.expired(now)).toList());
	}

	public record ListView(List<MedalGrant> medals) {
	}
}
