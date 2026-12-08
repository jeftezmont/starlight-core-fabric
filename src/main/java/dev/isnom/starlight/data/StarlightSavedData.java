package dev.isnom.starlight.data;

import com.mojang.serialization.Codec;
import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.profile.MedalDisplay;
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
		if (PrankLevels.SIN_PRANKS.equals(level)) {
			player.pvpPlus = false;
		}
		setDirty();
	}

	public boolean pvpPlus(UUID id) {
		StoredPlayer player = players.get(id);
		return player != null && player.pvpPlus && !PrankLevels.SIN_PRANKS.equals(level(id));
	}

	public void setPvpPlus(UUID id, String name, boolean enabled) {
		StoredPlayer player = getOrCreate(id);
		if (name != null && !name.isBlank()) {
			player.name = name;
		}
		player.pvpPlus = enabled && !PrankLevels.SIN_PRANKS.equals(level(id));
		setDirty();
	}

	public long levelChangedAt(UUID id) {
		StoredPlayer player = players.get(id);
		return player == null ? 0L : player.levelChangedAt;
	}

	public long levelLockRemainingMillis(UUID id, long now) {
		long changedAt = levelChangedAt(id);
		if (changedAt <= 0L) {
			return 0L;
		}
		long window = StarlightConfig.get().levelLockDays() * 86_400_000L;
		return Math.max(0L, changedAt + window - now);
	}

	public enum SelfLevelResult {
		OK,
		UNKNOWN,
		SAME,
		LOCKED
	}

	public SelfLevelResult selfSetLevel(UUID id, String name, String level, long now) {
		if (!StarlightConfig.get().levels.containsKey(level)) {
			return SelfLevelResult.UNKNOWN;
		}
		if (level.equals(this.level(id))) {
			return SelfLevelResult.SAME;
		}
		long remaining = levelLockRemainingMillis(id, now);
		if (remaining > 0L) {
			return SelfLevelResult.LOCKED;
		}
		setLevel(id, name, level);
		getOrCreate(id).levelChangedAt = now;
		setDirty();
		return SelfLevelResult.OK;
	}

	public void setLevel(UUID id, String name, String level, boolean restartLock) {
		setLevel(id, name, level);
		if (restartLock) {
			getOrCreate(id).levelChangedAt = System.currentTimeMillis();
			setDirty();
		}
	}

	public void saveProfile(UUID id, String name, String notes, String birthday, boolean shareLocation) {
		StoredPlayer player = getOrCreate(id);
		if (name != null && !name.isBlank()) {
			player.name = name;
		}
		player.notes = notes == null ? "" : notes;
		player.birthday = birthday == null ? "" : birthday;
		player.shareLocation = shareLocation;
		setDirty();
	}

	public void setBase(UUID id, String name, SavedSpot spot) {
		setSpot(id, name, false, spot);
	}

	public void setPortal(UUID id, String name, SavedSpot spot) {
		setSpot(id, name, true, spot);
	}

	public void clearBase(UUID id) {
		StoredPlayer player = players.get(id);
		if (player == null || player.base == null) {
			return;
		}
		player.base = null;
		setDirty();
	}

	public void clearPortal(UUID id) {
		StoredPlayer player = players.get(id);
		if (player == null || player.portal == null) {
			return;
		}
		player.portal = null;
		setDirty();
	}

	private void setSpot(UUID id, String name, boolean portal, SavedSpot spot) {
		StoredPlayer player = getOrCreate(id);
		if (name != null && !name.isBlank()) {
			player.name = name;
		}
		if (portal) {
			player.portal = spot;
		} else {
			player.base = spot;
		}
		setDirty();
	}

	public void clearLevelLock(UUID id) {
		StoredPlayer player = players.get(id);
		if (player == null || player.levelChangedAt == 0L) {
			return;
		}
		player.levelChangedAt = 0L;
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

	public void setExplicitRank(UUID id, String name, String rank) {
		StoredPlayer player = getOrCreate(id);
		if (name != null && !name.isBlank()) {
			player.name = name;
		}
		player.explicitRank = rank == null || rank.isBlank() ? null : rank;
		setDirty();
	}

	public String explicitRank(UUID id) {
		StoredPlayer player = players.get(id);
		if (player == null || player.explicitRank == null || player.explicitRank.isBlank()) {
			return null;
		}
		return player.explicitRank;
	}

	public String logicalTeam(UUID id) {
		StoredPlayer player = players.get(id);
		return player == null ? null : player.logicalTeam;
	}

	public boolean remove(UUID id) {
		if (players.remove(id) == null) {
			return false;
		}
		setDirty();
		return true;
	}

	public boolean absorb(UUID targetId, UUID sourceId, String targetName) {
		if (targetId == null || sourceId == null || targetId.equals(sourceId)) {
			return false;
		}
		StoredPlayer source = players.get(sourceId);
		if (source == null) {
			return false;
		}
		StoredPlayer target = getOrCreate(targetId);
		if (targetName != null && !targetName.isBlank()) {
			target.name = targetName;
		}
		boolean targetDefault = PrankLevels.SIN_PRANKS.equals(level(targetId)) && !target.pvpPlus;
		boolean sourceSet = source.level != null && !PrankLevels.SIN_PRANKS.equals(source.level);
		if (targetDefault && sourceSet) {
			target.level = source.level;
			target.pvpPlus = source.pvpPlus && !PrankLevels.SIN_PRANKS.equals(source.level);
			target.levelChangedAt = source.levelChangedAt;
		}
		for (MedalGrant grant : source.medals) {
			if (target.medal(grant.id()).isEmpty()) {
				target.medals.add(grant);
			}
		}
		if ((target.explicitRank == null || target.explicitRank.isBlank()) && source.explicitRank != null) {
			target.explicitRank = source.explicitRank;
		}
		if (!target.medalVisibilitySet && source.medalVisibilitySet) {
			target.medalVisibilitySet = true;
			target.hideAllMedals = source.hideAllMedals;
			target.visibleMedals.clear();
			target.visibleMedals.addAll(source.visibleMedals);
		}
		if ((target.notes == null || target.notes.isBlank()) && source.notes != null) {
			target.notes = source.notes;
		}
		if ((target.birthday == null || target.birthday.isBlank()) && source.birthday != null) {
			target.birthday = source.birthday;
		}
		if (target.base == null) {
			target.base = source.base;
		}
		if (target.portal == null) {
			target.portal = source.portal;
		}
		players.remove(sourceId);
		setDirty();
		return true;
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
		MedalDisplay.onGranted(player, medalId, !replaced, System.currentTimeMillis());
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
			player.visibleMedals.removeIf(medalId::equals);
			setDirty();
		}
		return removed;
	}

	public Set<UUID> purgeExpired(long now) {
		Set<UUID> changed = new HashSet<>();
		for (Map.Entry<UUID, StoredPlayer> entry : players.entrySet()) {
			StoredPlayer player = entry.getValue();
			boolean removed = player.medals.removeIf(medal -> medal.expired(now));
			boolean trimmed = player.visibleMedals.removeIf(id -> player.medal(id).isEmpty() || player.medal(id).get().expired(now));
			if (removed || trimmed) {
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
