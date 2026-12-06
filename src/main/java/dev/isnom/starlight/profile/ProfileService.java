package dev.isnom.starlight.profile;

import dev.isnom.starlight.StarlightCore;
import dev.isnom.starlight.command.DurationParser;
import dev.isnom.starlight.config.MedalEntry;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.SavedSpot;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StarlightSavedData.SelfLevelResult;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.prank.PrankLevels;
import dev.isnom.starlight.pvp.PvpGuard;
import dev.isnom.starlight.pvp.PvpToggle;
import dev.isnom.starlight.text.BadgeRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ProfileService {
	public static final Identifier CLICK_ID = Identifier.fromNamespaceAndPath(StarlightCore.MOD_ID, "perfil");

	public record Notice(boolean ok, Component message) {
	}

	private ProfileService() {
	}

	public static void handleClick(ServerPlayer player, Tag payload) {
		CompoundTag tag = payload instanceof CompoundTag compound ? compound : new CompoundTag();
		MinecraftServer server = player.level().getServer();
		boolean birthdayOk = applyTag(server, player.getUUID(), player.getGameProfile().name(), tag);
		if (!birthdayOk) {
			player.sendSystemMessage(Component.literal("El cumpleaños tiene que ser día/mes, por ejemplo 03/11."));
		}
		String action = tag.getStringOr("accion", "guardar");
		switch (action) {
			case "base" -> {
				markBase(player);
				ProfileScreens.openEditor(player);
			}
			case "base_borrar" -> {
				clearBase(player);
				ProfileScreens.openEditor(player);
			}
			case "portal" -> {
				markPortal(player);
				ProfileScreens.openEditor(player);
			}
			case "portal_borrar" -> {
				clearPortal(player);
				ProfileScreens.openEditor(player);
			}
			case "nivel" -> ProfileScreens.openLevel(player);
			case "medallero" -> ProfileScreens.openMedals(player);
			default -> {
				if (birthdayOk) {
					player.sendSystemMessage(Component.literal("Perfil guardado."));
				} else {
					ProfileScreens.openEditor(player);
				}
			}
		}
	}

	public static boolean applyTag(MinecraftServer server, UUID id, String name, CompoundTag tag) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.getOrCreate(id);
		String notes = ProfileText.sanitizeNotes(
			tag.contains("notas") ? tag.getStringOr("notas", "") : stored.notes,
			StarlightConfig.get().profileNotesMaxLength()
		);
		String birthdayValue = stored.birthday;
		boolean birthdayOk = true;
		if (tag.contains("cumple")) {
			Optional<String> parsed = ProfileText.birthday(tag.getStringOr("cumple", ""));
			if (parsed.isEmpty()) {
				birthdayOk = false;
			} else {
				birthdayValue = parsed.get();
			}
		}
		boolean share = stored.shareLocation;
		if (tag.contains("compartir")) {
			String value = tag.getStringOr("compartir", "si");
			share = "si".equalsIgnoreCase(value) || "true".equalsIgnoreCase(value) || "1".equals(value);
		}
		data.saveProfile(id, name, notes, birthdayValue, share);
		return birthdayOk;
	}

	public static void markBase(ServerPlayer player) {
		SavedSpot spot = here(player);
		StarlightSavedData data = StarlightSavedData.get(player.level().getServer());
		data.setBase(player.getUUID(), player.getGameProfile().name(), spot);
		player.sendSystemMessage(Component.literal("Base marcada en " + spot.format() + "."));
	}

	public static void markPortal(ServerPlayer player) {
		SavedSpot spot = here(player);
		StarlightSavedData data = StarlightSavedData.get(player.level().getServer());
		data.setPortal(player.getUUID(), player.getGameProfile().name(), spot);
		player.sendSystemMessage(Component.literal("Portal marcado en " + spot.format() + "."));
	}

	public static void clearBase(ServerPlayer player) {
		StarlightSavedData data = StarlightSavedData.get(player.level().getServer());
		StoredPlayer stored = data.players().get(player.getUUID());
		if (stored == null || stored.base == null) {
			player.sendSystemMessage(Component.literal("No tienes una base marcada."));
			return;
		}
		data.clearBase(player.getUUID());
		player.sendSystemMessage(Component.literal("Base eliminada."));
	}

	public static void clearPortal(ServerPlayer player) {
		StarlightSavedData data = StarlightSavedData.get(player.level().getServer());
		StoredPlayer stored = data.players().get(player.getUUID());
		if (stored == null || stored.portal == null) {
			player.sendSystemMessage(Component.literal("No tienes un portal marcado."));
			return;
		}
		data.clearPortal(player.getUUID());
		player.sendSystemMessage(Component.literal("Portal eliminado."));
	}

	public static Notice setOwnLevel(ServerPlayer player, String levelId) {
		MinecraftServer server = player.level().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		SelfLevelResult result = data.selfSetLevel(player.getUUID(), player.getGameProfile().name(), levelId, System.currentTimeMillis());
		return switch (result) {
			case UNKNOWN -> new Notice(false, Component.literal("No existe el nivel «" + levelId + "». Niveles: " + String.join(", ", StarlightConfig.get().levels.keySet()) + "."));
			case SAME -> new Notice(false, Component.literal("Ya tienes ese nivel de pranks."));
			case LOCKED -> new Notice(false, Component.literal("Podrás cambiar tu nivel de nuevo en " + DurationParser.formatRemaining(data.levelLockRemainingMillis(player.getUUID(), System.currentTimeMillis())) + "."));
			case OK -> {
				DisplayTeams.refresh(player);
				yield new Notice(true, Component.literal("Tu nivel de pranks ahora es ").append(BadgeRenderer.levelLabel(levelId)).append(". " + lockSentence(data, player.getUUID())));
			}
		};
	}

	public static Notice toggleOwnPvp(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		boolean enabled = !data.pvpPlus(player.getUUID());
		PvpToggle.Result result = PvpToggle.trySet(server, player.getUUID(), player.getGameProfile().name(), enabled, false);
		return switch (result) {
			case NEEDS_LEVEL -> new Notice(false, Component.literal("Necesitas un nivel de pranks primero. Sin pranks no puede llevar +."));
			case COOLDOWN -> new Notice(false, Component.literal("Espera " + DurationParser.formatRemaining(PvpToggle.cooldownRemainingMillis(player.getUUID())) + " para volver a cambiar tu PvP."));
			case COMBAT -> new Notice(false, Component.literal("No puedes quitar el + durante un combate. Espera " + DurationParser.formatRemaining(PvpGuard.combatRemainingMillis(player.getUUID())) + "."));
			case OK -> {
				DisplayTeams.refresh(player);
				yield new Notice(true, Component.literal(enabled ? "PvP +: activado." : "PvP +: desactivado."));
			}
		};
	}

	public static String lockSentence(StarlightSavedData data, UUID id) {
		long remaining = data.levelLockRemainingMillis(id, System.currentTimeMillis());
		if (remaining <= 0L) {
			return "Puedes cambiar tu nivel ahora.";
		}
		return "Podrás cambiar tu nivel de nuevo en " + DurationParser.formatRemaining(remaining) + ".";
	}

	public static boolean isOp(CommandSourceStack source) {
		return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
	}

	public static List<Component> viewLines(MinecraftServer server, UUID id, String name, boolean op) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.players().get(id);
		long now = System.currentTimeMillis();
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal("Perfil de " + name).withStyle(ChatFormatting.AQUA));
		String birthday = stored == null || stored.birthday == null || stored.birthday.isBlank() ? "-" : stored.birthday;
		lines.add(Component.literal("Cumpleaños: " + birthday));
		String notes = stored == null || stored.notes == null || stored.notes.isBlank() ? "-" : stored.notes;
		lines.add(Component.literal("Notas: " + notes));
		boolean share = stored == null || stored.shareLocation;
		if (share || op) {
			lines.add(Component.literal("Base: " + spot(stored == null ? null : stored.base)));
			lines.add(Component.literal("Portal: " + spot(stored == null ? null : stored.portal)));
		}
		lines.add(Component.literal("Rango: ").append(rank(server, id)));
		lines.add(Component.literal("Medallero: ").append(medallero(stored, now, op)));
		return lines;
	}

	public static List<Component> editorLines(MinecraftServer server, UUID id) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.players().get(id);
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal("Editando tu perfil").withStyle(ChatFormatting.YELLOW));
		lines.add(Component.literal("Base: " + spot(stored == null ? null : stored.base)));
		lines.add(Component.literal("Portal: " + spot(stored == null ? null : stored.portal)));
		lines.add(Component.literal("Nivel de Pranks: ").append(prankIcon(data, id)));
		lines.add(Component.literal("Notas: " + (stored == null || stored.notes == null || stored.notes.isBlank() ? "-" : stored.notes)));
		lines.add(Component.literal("Cumpleaños: " + (stored == null || stored.birthday == null || stored.birthday.isBlank() ? "-" : stored.birthday)));
		lines.add(Component.literal("Compartir ubicación: " + (stored == null || stored.shareLocation ? "sí" : "no")));
		lines.add(Component.literal("No se pudo abrir el diálogo. Puedes usar /prank nivel, /prank pvp y /medallas."));
		return lines;
	}

	public static MutableComponent prankIcon(StarlightSavedData data, UUID id) {
		return BadgeRenderer.badges(data.level(id), data.pvpPlus(id), List.of());
	}

	public static MutableComponent medallero(StoredPlayer stored, long now, boolean op) {
		String level = stored == null || stored.level == null ? PrankLevels.SIN_PRANKS : stored.level;
		boolean plus = stored != null && stored.pvpPlus;
		List<MedalGrant> visible = MedalDisplay.visible(stored, now);
		MutableComponent row = BadgeRenderer.badges(level, plus, visible);
		if (!op) {
			return row;
		}
		for (MedalGrant grant : MedalDisplay.owned(stored, now)) {
			boolean shown = visible.stream().anyMatch(medal -> medal.id().equals(grant.id()));
			if (shown) {
				continue;
			}
			MedalEntry medal = StarlightConfig.get().medal(grant.id());
			if (medal == null) {
				continue;
			}
			row.append(Component.literal(" "));
			row.append(BadgeRenderer.icon(medal.icon, medal.name, StarlightConfig.color(medal.color, 0xFFFFFF), medal.bold, medal.description));
			row.append(Component.literal(" (oculta)").withStyle(ChatFormatting.GRAY));
		}
		return row;
	}

	public static Component rank(MinecraftServer server, UUID id) {
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		if (online != null && online.getTeam() instanceof PlayerTeam team && !blank(team.getPlayerPrefix())) {
			return team.getPlayerPrefix();
		}
		String logical = StarlightSavedData.get(server).logicalTeam(id);
		if (logical != null) {
			PlayerTeam team = server.getScoreboard().getPlayerTeam(logical);
			if (team != null && !blank(team.getPlayerPrefix())) {
				return team.getPlayerPrefix();
			}
		}
		return Component.literal("-");
	}

	public static String spot(SavedSpot spot) {
		return spot == null ? "-" : spot.format();
	}

	public static void sendLines(CommandSourceStack source, List<Component> lines) {
		for (Component line : lines) {
			source.sendSuccess(() -> line, false);
		}
	}

	public static void sendLines(ServerPlayer player, List<Component> lines) {
		for (Component line : lines) {
			player.sendSystemMessage(line);
		}
	}

	private static SavedSpot here(ServerPlayer player) {
		BlockPos pos = player.blockPosition();
		String dimension = player.level().dimension().identifier().toString();
		return new SavedSpot(dimension, pos.getX(), pos.getY(), pos.getZ());
	}

	private static boolean blank(Component component) {
		return component == null || (component.getString().isEmpty() && component.getSiblings().isEmpty());
	}
}
