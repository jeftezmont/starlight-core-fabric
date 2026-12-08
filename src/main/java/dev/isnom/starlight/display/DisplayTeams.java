package dev.isnom.starlight.display;

import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.auth.EasyAuthGate;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.identity.PlayerRecords;
import dev.isnom.starlight.profile.MedalDisplay;
import dev.isnom.starlight.rank.Ranks;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;
import net.minecraft.world.scores.TeamColor;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class DisplayTeams {
	public static final String TEAM_PREFIX = "starlight_";
	public static final String LEGACY_PREFIX = "slc.";

	private static int tick;
	private static final Map<UUID, Boolean> AUTH_SEEN = new HashMap<>();
	private static final Set<String> WARNED = new HashSet<>();

	private DisplayTeams() {
	}

	public static void register() {
		ServerPlayerEvents.JOIN.register(player -> {
			refresh(player);
			rebroadcastTabs(player.level().getServer());
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> refresh(newPlayer));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer player = handler.getPlayer();
			AUTH_SEEN.remove(player.getUUID());
			WARNED.removeIf(key -> key.startsWith(player.getUUID() + "|"));
			leaveManagedTeam(server, player.getScoreboardName());
		});
		ServerTickEvents.END_SERVER_TICK.register(DisplayTeams::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(DisplayTeams::sweepLegacyTeams);
	}

	public static boolean isManaged(String name) {
		return name != null && (name.startsWith(TEAM_PREFIX) || name.startsWith(LEGACY_PREFIX));
	}

	public static boolean isManaged(PlayerTeam team) {
		return team != null && isManaged(team.getName());
	}

	public static void refresh(ServerPlayer player) {
		if (player == null) {
			return;
		}
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		String name = player.getGameProfile().name();
		PlayerRecords.migrateInto(server, player.getUUID(), name);
		sync(server, player.getUUID(), player.getScoreboardName() == null ? name : player.getScoreboardName());
	}

	public static void sync(MinecraftServer server, UUID id, String name) {
		if (name == null || name.isBlank()) {
			return;
		}
		StarlightSavedData data = StarlightSavedData.get(server);
		data.rememberName(id, name);
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		boolean show = online == null || EasyAuthGate.allowsBadges(online);
		Scoreboard scoreboard = server.getScoreboard();
		PlayerTeam current = scoreboard.getPlayersTeam(name);
		if (!show || !StarlightConfig.get().ranks().useTeams()) {
			if (isManaged(current)) {
				removeFrom(scoreboard, name, current);
			}
			if (online != null) {
				broadcastTab(online);
			}
			return;
		}
		String mappedName = Ranks.effective(server, id, name).existingTeam();
		PlayerTeam mapped = mappedName.isBlank() ? null : scoreboard.getPlayerTeam(mappedName);
		if (!mappedName.isBlank() && mapped == null) {
			warnOnce(id + "|missing|" + mappedName, "{}: el rango pide el equipo '{}' y no existe. Se crea un equipo starlight_.", name, mappedName);
		}
		if (current != null && !isManaged(current) && current != mapped) {
			warnOnce(id + "|" + current.getName(), "{} está en el equipo ajeno '{}'. No se mueve. El rango y las medallas solo salen en el chat y en el tab.", name, current.getName());
			if (online != null) {
				broadcastTab(online);
			}
			return;
		}
		PlayerTeam target;
		if (mapped != null) {
			target = mapped;
			applyAffixes(target, server, id, name, false);
		} else {
			String teamName = teamName(server, id, name);
			target = scoreboard.getPlayerTeam(teamName);
			if (target == null) {
				target = scoreboard.addPlayerTeam(teamName);
			}
			configureCreated(target);
			applyAffixes(target, server, id, name, true);
		}
		if (current != target) {
			scoreboard.addPlayerToTeam(name, target);
		}
		stripManagedMembership(scoreboard, name, target);
		dropEmptyManaged(scoreboard, target);
		if (online != null) {
			broadcastTab(online);
		}
	}

	public static int clearManaged(MinecraftServer server) {
		int removed = removeTeams(server, true);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			refresh(player);
		}
		return removed;
	}

	public static int clearAll(MinecraftServer server) {
		int removed = removeTeams(server, false);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			refresh(player);
		}
		return removed;
	}

	public static Component composeSuffix(Component badges, Component vanillaSuffix) {
		MutableComponent suffix = Component.empty().append(Component.literal(" ")).append(badges);
		if (hasText(vanillaSuffix)) {
			suffix.append(vanillaSuffix);
		}
		return suffix;
	}

	private static void sweepLegacyTeams(MinecraftServer server) {
		List<PlayerTeam> legacy = new ArrayList<>();
		for (PlayerTeam team : server.getScoreboard().getPlayerTeams()) {
			if (team.getName().startsWith(LEGACY_PREFIX)) {
				legacy.add(team);
			}
		}
		for (PlayerTeam team : legacy) {
			server.getScoreboard().removePlayerTeam(team);
		}
	}

	private static int removeTeams(MinecraftServer server, boolean managedOnly) {
		List<PlayerTeam> doomed = new ArrayList<>();
		for (PlayerTeam team : server.getScoreboard().getPlayerTeams()) {
			if (!managedOnly || isManaged(team)) {
				doomed.add(team);
			}
		}
		for (PlayerTeam team : doomed) {
			server.getScoreboard().removePlayerTeam(team);
		}
		return doomed.size();
	}

	private static void leaveManagedTeam(MinecraftServer server, String name) {
		PlayerTeam current = server.getScoreboard().getPlayersTeam(name);
		if (isManaged(current)) {
			removeFrom(server.getScoreboard(), name, current);
		}
	}

	private static void removeFrom(Scoreboard scoreboard, String name, PlayerTeam team) {
		if (team == null || scoreboard.getPlayersTeam(name) != team) {
			return;
		}
		scoreboard.removePlayerFromTeam(name, team);
		dropIfEmpty(scoreboard, team);
	}

	private static void stripManagedMembership(Scoreboard scoreboard, String member, PlayerTeam keep) {
		List<PlayerTeam> teams = new ArrayList<>(scoreboard.getPlayerTeams());
		for (PlayerTeam team : teams) {
			if (team == keep || !isManaged(team) || !team.getPlayers().contains(member)) {
				continue;
			}
			removeFrom(scoreboard, member, team);
		}
	}

	private static void dropIfEmpty(Scoreboard scoreboard, PlayerTeam team) {
		if (isManaged(team) && team.getPlayers().isEmpty()) {
			scoreboard.removePlayerTeam(team);
		}
	}

	private static void dropEmptyManaged(Scoreboard scoreboard, PlayerTeam keep) {
		List<PlayerTeam> empty = new ArrayList<>();
		for (PlayerTeam team : scoreboard.getPlayerTeams()) {
			if (team != keep && isManaged(team) && team.getPlayers().isEmpty()) {
				empty.add(team);
			}
		}
		for (PlayerTeam team : empty) {
			scoreboard.removePlayerTeam(team);
		}
	}

	private static void configureCreated(PlayerTeam team) {
		if (!team.isAllowFriendlyFire()) {
			team.setAllowFriendlyFire(true);
		}
		if (team.canSeeFriendlyInvisibles()) {
			team.setSeeFriendlyInvisibles(false);
		}
		if (team.getNameTagVisibility() != Team.Visibility.ALWAYS) {
			team.setNameTagVisibility(Team.Visibility.ALWAYS);
		}
		if (team.getCollisionRule() != Team.CollisionRule.ALWAYS) {
			team.setCollisionRule(Team.CollisionRule.ALWAYS);
		}
		Optional<TeamColor> color = teamColor();
		if (!color.equals(team.getColor())) {
			team.setColor(color);
		}
	}

	private static Optional<TeamColor> teamColor() {
		String raw = StarlightConfig.get().ranks().teamColor();
		if (raw.isBlank()) {
			return Optional.empty();
		}
		TeamColor parsed = TeamColor.byName(raw.toLowerCase());
		return parsed == null ? Optional.empty() : Optional.of(parsed);
	}

	private static void applyAffixes(PlayerTeam team, MinecraftServer server, UUID id, String name, boolean created) {
		Component prefix = NamePlate.prefix(server, id, name);
		Component suffix = NamePlate.suffix(server, id);
		team.setPlayerPrefix(prefix);
		team.setPlayerSuffix(suffix);
		if (created) {
			configureCreated(team);
		}
	}

	private static String teamName(MinecraftServer server, UUID id, String name) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.players().get(id);
		StringBuilder medals = new StringBuilder();
		for (var medal : MedalDisplay.visible(stored, System.currentTimeMillis())) {
			medals.append(medal.id()).append(',');
		}
		String rank = Ranks.effectiveId(server, id, name);
		String key = rank + "#" + data.level(id) + "#" + (data.pvpPlus(id) ? "+" : "-") + "#" + medals;
		String hex = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
		return TEAM_PREFIX + hex.substring(0, 8);
	}

	private static void broadcastTab(ServerPlayer player) {
		if (player.connection == null) {
			return;
		}
		MinecraftServer server = player.level().getServer();
		var packet = new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, player);
		for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
			if (viewer.connection != null) {
				viewer.connection.send(packet);
			}
		}
	}

	private static void rebroadcastTabs(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			broadcastTab(player);
		}
	}

	private static void warnOnce(String key, String message, Object... args) {
		if (!WARNED.add(key)) {
			return;
		}
		StarlightCore.LOGGER.warn(message, args);
	}

	private static boolean hasText(Component component) {
		return component != null && (!component.getString().isEmpty() || !component.getSiblings().isEmpty());
	}

	private static void tick(MinecraftServer server) {
		tick++;
		if (tick % 20 != 0) {
			return;
		}
		Set<UUID> changed = StarlightSavedData.get(server).purgeExpired(System.currentTimeMillis());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			boolean allowed = EasyAuthGate.allowsBadges(player);
			Boolean previous = AUTH_SEEN.put(player.getUUID(), allowed);
			if (previous != null && previous != allowed) {
				changed.add(player.getUUID());
			}
		}
		for (UUID id : changed) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				refresh(player);
			}
		}
	}

}
