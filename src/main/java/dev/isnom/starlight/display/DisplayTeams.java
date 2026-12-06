package dev.isnom.starlight.display;

import dev.isnom.starlight.auth.EasyAuthGate;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.profile.MedalDisplay;
import dev.isnom.starlight.text.BadgeRenderer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class DisplayTeams {
	public static final String TEAM_PREFIX = "slc.";
	public static boolean updating;

	private static int tick;
	private static final Map<UUID, Boolean> AUTH_SEEN = new HashMap<>();

	private DisplayTeams() {
	}

	public static void register() {
		ServerPlayerEvents.JOIN.register(DisplayTeams::refresh);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> refresh(newPlayer));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> AUTH_SEEN.remove(handler.getPlayer().getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(DisplayTeams::tick);
	}

	public static boolean isDisplayTeam(String name) {
		return name != null && name.startsWith(TEAM_PREFIX);
	}

	public static void onJoinedTeam(MinecraftServer server, String playerName, PlayerTeam team) {
		if (updating || team == null || isDisplayTeam(team.getName())) {
			return;
		}
		ServerPlayer online = server.getPlayerList().getPlayer(playerName);
		if (online != null) {
			StarlightSavedData.get(server).setLogicalTeam(online.getUUID(), team.getName());
			StarlightSavedData.get(server).rememberName(online.getUUID(), playerName);
			refresh(online);
			return;
		}
		StarlightSavedData.get(server).findByName(playerName).ifPresent(id -> {
			StarlightSavedData.get(server).setLogicalTeam(id, team.getName());
		});
	}

	public static void onLeftTeam(MinecraftServer server, String playerName, PlayerTeam team) {
		if (updating || team == null) {
			return;
		}
		if (!isDisplayTeam(team.getName())) {
			return;
		}
		ServerPlayer online = server.getPlayerList().getPlayer(playerName);
		if (online != null) {
			StarlightSavedData.get(server).setLogicalTeam(online.getUUID(), null);
			refresh(online);
			return;
		}
		StarlightSavedData.get(server).findByName(playerName).ifPresent(id -> StarlightSavedData.get(server).setLogicalTeam(id, null));
	}

	public static void onLogicalTeamChanged(MinecraftServer server, PlayerTeam team) {
		if (updating || team == null || isDisplayTeam(team.getName())) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (team.getName().equals(StarlightSavedData.get(server).logicalTeam(player.getUUID()))) {
				refresh(player);
			}
		}
	}

	public static void onLogicalTeamRemoved(MinecraftServer server, String teamName) {
		if (updating || isDisplayTeam(teamName)) {
			return;
		}
		StarlightSavedData data = StarlightSavedData.get(server);
		for (var entry : data.players().entrySet()) {
			if (teamName.equals(entry.getValue().logicalTeam)) {
				data.setLogicalTeam(entry.getKey(), null);
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			refresh(player);
		}
	}

	public static void refresh(ServerPlayer player) {
		MinecraftServer server = ((ServerLevel) player.level()).getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		data.rememberName(player.getUUID(), player.getGameProfile().name());
		PlayerTeam current = player.getTeam();
		if (current != null && !isDisplayTeam(current.getName())) {
			data.setLogicalTeam(player.getUUID(), current.getName());
		}
		String logicalName = data.logicalTeam(player.getUUID());
		ServerScoreboard scoreboard = server.getScoreboard();
		PlayerTeam logical = logicalName == null ? null : scoreboard.getPlayerTeam(logicalName);
		if (logical != null && isDisplayTeam(logical.getName())) {
			logical = null;
			logicalName = null;
		}
		if (!EasyAuthGate.allowsBadges(player)) {
			conceal(player, scoreboard, logical);
			return;
		}
		StoredPlayer stored = data.players().get(player.getUUID());
		String level = data.level(player.getUUID());
		boolean pvpPlus = data.pvpPlus(player.getUUID());
		MutableComponent badges = BadgeRenderer.badges(level, pvpPlus, MedalDisplay.visible(stored, System.currentTimeMillis()));
		String teamName = teamName(logicalName, level, stored);
		updating = true;
		try {
			PlayerTeam display = scoreboard.getPlayerTeam(teamName);
			if (display == null) {
				display = scoreboard.addPlayerTeam(teamName);
			}
			apply(display, badges, logical);
			if (player.getTeam() != display) {
				scoreboard.addPlayerToTeam(player.getScoreboardName(), display);
			}
			removeEmptyDisplayTeams(scoreboard, display);
		} finally {
			updating = false;
		}
	}

	private static void conceal(ServerPlayer player, ServerScoreboard scoreboard, PlayerTeam logical) {
		updating = true;
		try {
			PlayerTeam current = player.getTeam();
			if (current != null && isDisplayTeam(current.getName())) {
				if (logical != null) {
					scoreboard.addPlayerToTeam(player.getScoreboardName(), logical);
				} else {
					scoreboard.removePlayerFromTeam(player.getScoreboardName());
				}
			}
			removeEmptyDisplayTeams(scoreboard, null);
		} finally {
			updating = false;
		}
	}

	private static void removeEmptyDisplayTeams(ServerScoreboard scoreboard, PlayerTeam keep) {
		List<PlayerTeam> empty = new ArrayList<>();
		for (PlayerTeam candidate : scoreboard.getPlayerTeams()) {
			if (candidate != keep && isDisplayTeam(candidate.getName()) && candidate.getPlayers().isEmpty()) {
				empty.add(candidate);
			}
		}
		for (PlayerTeam candidate : empty) {
			scoreboard.removePlayerTeam(candidate);
		}
	}

	public static Component composeSuffix(Component badges, Component vanillaSuffix) {
		MutableComponent suffix = Component.empty().append(Component.literal(" ")).append(badges);
		if (hasText(vanillaSuffix)) {
			suffix.append(vanillaSuffix);
		}
		return suffix;
	}

	private static boolean hasText(Component component) {
		return component != null && (!component.getString().isEmpty() || !component.getSiblings().isEmpty());
	}

	private static void apply(PlayerTeam display, Component badges, PlayerTeam logical) {
		Component prefix = logical == null || logical.getPlayerPrefix() == null ? Component.empty() : logical.getPlayerPrefix();
		Component suffix = composeSuffix(badges, logical == null ? Component.empty() : logical.getPlayerSuffix());
		if (!prefix.equals(display.getPlayerPrefix())) {
			display.setPlayerPrefix(prefix);
		}
		if (!suffix.equals(display.getPlayerSuffix())) {
			display.setPlayerSuffix(suffix);
		}
		boolean friendly = logical == null || logical.isAllowFriendlyFire();
		if (display.isAllowFriendlyFire() != friendly) {
			display.setAllowFriendlyFire(friendly);
		}
		boolean see = logical != null && logical.canSeeFriendlyInvisibles();
		if (display.canSeeFriendlyInvisibles() != see) {
			display.setSeeFriendlyInvisibles(see);
		}
		Team.Visibility nameTag = logical == null ? Team.Visibility.ALWAYS : logical.getNameTagVisibility();
		if (display.getNameTagVisibility() != nameTag) {
			display.setNameTagVisibility(nameTag);
		}
		Team.Visibility death = logical == null ? Team.Visibility.ALWAYS : logical.getDeathMessageVisibility();
		if (display.getDeathMessageVisibility() != death) {
			display.setDeathMessageVisibility(death);
		}
		Team.CollisionRule collision = logical == null ? Team.CollisionRule.ALWAYS : logical.getCollisionRule();
		if (display.getCollisionRule() != collision) {
			display.setCollisionRule(collision);
		}
		var color = logical == null ? Optional.<net.minecraft.world.scores.TeamColor>empty() : logical.getColor();
		if (!color.equals(display.getColor())) {
			display.setColor(color);
		}
	}

	private static String teamName(String logicalName, String level, StoredPlayer stored) {
		StringBuilder medals = new StringBuilder();
		if (stored != null) {
			if (stored.hideAllMedals) {
				medals.append("hide");
			}
			for (var medal : MedalDisplay.visible(stored, System.currentTimeMillis())) {
				medals.append(medal.id()).append(',');
			}
		}
		String key = (logicalName == null ? "" : logicalName) + "#" + (level == null ? PrankLevels.SIN_PRANKS : level) + "#" + (stored != null && stored.pvpPlus ? "+" : "-") + "#" + medals;
		String hex = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
		return TEAM_PREFIX + hex;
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

	public static boolean sameLogicalTeamBlocksDamage(MinecraftServer server, UUID first, UUID second) {
		if (first.equals(second)) {
			return false;
		}
		StarlightSavedData data = StarlightSavedData.get(server);
		String teamA = data.logicalTeam(first);
		String teamB = data.logicalTeam(second);
		if (teamA == null || !teamA.equals(teamB)) {
			return false;
		}
		PlayerTeam team = server.getScoreboard().getPlayerTeam(teamA);
		return team != null && !team.isAllowFriendlyFire();
	}

	public static boolean prefixContains(Component prefix, String text) {
		return prefix != null && prefix.getString().contains(Objects.toString(text, ""));
	}
}
