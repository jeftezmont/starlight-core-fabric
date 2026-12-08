package dev.isnom.starlight.profile;

import dev.isnom.starlight.config.MedalEntry;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StoredPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class MedalDisplay {
	private MedalDisplay() {
	}

	public static List<MedalGrant> owned(StoredPlayer player, long now) {
		if (player == null) {
			return List.of();
		}
		return player.medals.stream().filter(medal -> !medal.expired(now)).toList();
	}

	public static List<MedalGrant> dialogOrder(StoredPlayer player, long now) {
		List<MedalGrant> visible = new ArrayList<>(visible(player, now));
		List<MedalGrant> hidden = new ArrayList<>();
		for (MedalGrant grant : owned(player, now)) {
			if (visible.stream().noneMatch(shown -> shown.id().equals(grant.id()))) {
				hidden.add(grant);
			}
		}
		hidden.sort(Comparator.comparing(MedalDisplay::sortName, String.CASE_INSENSITIVE_ORDER).thenComparing(MedalGrant::id));
		List<MedalGrant> ordered = new ArrayList<>(visible);
		ordered.addAll(hidden);
		return ordered;
	}

	public static Component fullMessage() {
		return Component.literal("Máximo " + StarlightConfig.get().maxVisibleMedals() + " visibles").withStyle(ChatFormatting.RED);
	}

	public static List<MedalGrant> visible(StoredPlayer player, long now) {
		List<MedalGrant> owned = owned(player, now);
		if (player == null || player.hideAllMedals) {
			return List.of();
		}
		int max = StarlightConfig.get().maxVisibleMedals();
		if (!player.medalVisibilitySet) {
			return owned.stream().limit(max).toList();
		}
		List<MedalGrant> shown = new ArrayList<>();
		for (String id : player.visibleMedals) {
			for (MedalGrant grant : owned) {
				if (grant.id().equals(id) && shown.stream().noneMatch(existing -> existing.id().equals(id)) && shown.size() < max) {
					shown.add(grant);
				}
			}
		}
		return shown;
	}

	public static void onGranted(StoredPlayer player, String medalId, boolean created, long now) {
		if (!created || player.hideAllMedals || contains(player.visibleMedals, medalId)) {
			return;
		}
		if (!player.medalVisibilitySet) {
			return;
		}
		if (visible(player, now).size() < StarlightConfig.get().maxVisibleMedals()) {
			player.visibleMedals.add(medalId);
		}
	}

	public static String show(StoredPlayer player, String medalId, Integer position, long now) {
		if (!owns(player, medalId, now)) {
			return "No tienes la medalla «" + medalId + "».";
		}
		int max = StarlightConfig.get().maxVisibleMedals();
		if (position != null && position > max) {
			return "Solo puedes mostrar " + max + " medallas. La posición tiene que estar entre 1 y " + max + ".";
		}
		if (player.hideAllMedals) {
			player.hideAllMedals = false;
			player.visibleMedals.clear();
			player.medalVisibilitySet = true;
		} else {
			materialize(player, now);
		}
		boolean already = player.visibleMedals.removeIf(medalId::equals);
		if (!already && player.visibleMedals.size() >= max) {
			return "Solo puedes mostrar " + max + " medallas. Oculta una antes.";
		}
		int index = player.visibleMedals.size();
		if (position != null) {
			index = Math.min(Math.max(1, position), player.visibleMedals.size() + 1) - 1;
		}
		player.visibleMedals.add(index, medalId);
		player.hideAllMedals = false;
		player.medalVisibilitySet = true;
		return null;
	}

	public static String hide(StoredPlayer player, String medalId, long now) {
		if (!owns(player, medalId, now) && player.medal(medalId).isEmpty()) {
			return "No tienes la medalla «" + medalId + "».";
		}
		materialize(player, now);
		player.visibleMedals.removeIf(medalId::equals);
		return null;
	}

	public static String order(StoredPlayer player, List<String> ids, long now) {
		int max = StarlightConfig.get().maxVisibleMedals();
		if (ids.size() > max) {
			return "Solo puedes mostrar " + max + " medallas.";
		}
		if (ids.stream().distinct().count() != ids.size()) {
			return "No repitas medallas en el orden.";
		}
		for (String id : ids) {
			if (!owns(player, id, now)) {
				return "No tienes la medalla «" + id + "».";
			}
		}
		player.hideAllMedals = false;
		player.medalVisibilitySet = true;
		player.visibleMedals.clear();
		player.visibleMedals.addAll(ids);
		return null;
	}

	public static void hideAll(StoredPlayer player) {
		player.hideAllMedals = true;
		player.medalVisibilitySet = true;
		player.visibleMedals.clear();
	}

	public static void showAll(StoredPlayer player, long now) {
		player.hideAllMedals = false;
		player.medalVisibilitySet = true;
		player.visibleMedals.clear();
		int max = StarlightConfig.get().maxVisibleMedals();
		for (MedalGrant grant : owned(player, now)) {
			if (player.visibleMedals.size() >= max) {
				break;
			}
			player.visibleMedals.add(grant.id());
		}
	}

	public static String move(StoredPlayer player, String medalId, int delta, long now) {
		materialize(player, now);
		int index = player.visibleMedals.indexOf(medalId);
		if (index < 0) {
			return "Esa medalla no está visible.";
		}
		int target = index + delta;
		if (target < 0 || target >= player.visibleMedals.size()) {
			return null;
		}
		player.visibleMedals.add(target, player.visibleMedals.remove(index));
		return null;
	}

	private static void materialize(StoredPlayer player, long now) {
		if (player.medalVisibilitySet) {
			player.visibleMedals.removeIf(id -> !owns(player, id, now));
			return;
		}
		List<String> implied = new ArrayList<>();
		for (MedalGrant grant : owned(player, now)) {
			if (implied.size() >= StarlightConfig.get().maxVisibleMedals()) {
				break;
			}
			implied.add(grant.id());
		}
		player.visibleMedals.clear();
		player.visibleMedals.addAll(implied);
		player.medalVisibilitySet = true;
	}

	private static String sortName(MedalGrant grant) {
		MedalEntry medal = StarlightConfig.get().medal(grant.id());
		if (medal == null || medal.name == null || medal.name.isBlank()) {
			return grant.id();
		}
		return medal.name;
	}

	private static boolean owns(StoredPlayer player, String medalId, long now) {
		return player.medal(medalId).filter(grant -> !grant.expired(now)).isPresent();
	}

	private static boolean contains(List<String> ids, String medalId) {
		return ids.stream().anyMatch(medalId::equals);
	}
}
