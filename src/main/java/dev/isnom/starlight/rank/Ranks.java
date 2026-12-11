package dev.isnom.starlight.rank;

import dev.isnom.starlight.config.RankEntry;
import dev.isnom.starlight.config.RankSettings;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;

import java.util.UUID;

public final class Ranks {
	private Ranks() {
	}

	public static String effectiveId(MinecraftServer server, UUID id, String name) {
		RankSettings settings = StarlightConfig.get().ranks();
		String explicit = StarlightSavedData.get(server).explicitRank(id);
		if (explicit != null && settings.entries != null && settings.entries.containsKey(explicit)) {
			return explicit;
		}
		if (isOperator(server.getProfilePermissions(new NameAndId(id, name == null ? "" : name)))) {
			String opRank = settings.opRank();
			if (settings.entries != null && settings.entries.containsKey(opRank)) {
				return opRank;
			}
		}
		String fallback = settings.defaultRank();
		if (settings.entries != null && settings.entries.containsKey(fallback)) {
			return fallback;
		}
		return "miembro";
	}

	public static RankEntry effective(MinecraftServer server, UUID id, String name) {
		String idKey = effectiveId(server, id, name);
		RankEntry entry = StarlightConfig.get().rank(idKey);
		if (entry != null) {
			return entry;
		}
		return new RankEntry(idKey, "#FFFFFF", true, "");
	}

	public static boolean assigned(MinecraftServer server, UUID id) {
		return StarlightSavedData.get(server).explicitRank(id) != null;
	}

	public static MutableComponent label(RankEntry entry) {
		String text = entry == null || entry.label == null || entry.label.isBlank() ? "?" : entry.label;
		int color = StarlightConfig.color(entry == null ? null : entry.color, 0xFFFFFF);
		boolean bold = entry == null || entry.bold();
		return Component.literal(text).withStyle(style -> style.withColor(color).withBold(bold));
	}

	public static boolean isOperator(PermissionSet permissions) {
		if (permissions == null) {
			return false;
		}
		PermissionLevel required = PermissionLevel.byId(StarlightConfig.get().ranks().opLevel());
		if (permissions instanceof LevelBasedPermissionSet levels) {
			return levels.level().isEqualOrHigherThan(required);
		}
		return CommandPermissionLevels.LEVEL_GAMEMASTERS.check(permissions);
	}

	public static boolean canManage(CommandSourceStack source) {
		if (isOperator(source.permissions())) {
			return true;
		}
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			return false;
		}
		return "admin".equals(effectiveId(source.getServer(), player.getUUID(), player.getGameProfile().name()));
	}

	public static String nameOf(MinecraftServer server, UUID id) {
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		if (online != null && online.getGameProfile().name() != null) {
			return online.getGameProfile().name();
		}
		StoredPlayer stored = StarlightSavedData.get(server).players().get(id);
		if (stored != null && stored.name != null && !stored.name.isBlank()) {
			return stored.name;
		}
		return "";
	}
}
