package dev.isnom.starlight.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.isnom.starlight.config.LevelEntry;
import dev.isnom.starlight.config.MedalEntry;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.data.StarlightSavedData.SelfLevelResult;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.identity.PlayerIdentity;
import dev.isnom.starlight.identity.PlayerRecords;
import dev.isnom.starlight.pvp.PvpToggle;
import dev.isnom.starlight.text.BadgeRenderer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Predicate;

public final class StarlightCommands {
	private StarlightCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
			dispatcher.register(Commands.literal("prank")
				.executes(StarlightCommands::ownLevel)
				.then(Commands.literal("nivel")
					.then(Commands.argument("nivel", StringArgumentType.word())
						.suggests((context, builder) -> SharedSuggestionProvider.suggest(
							StarlightConfig.get().levels.keySet(),
							builder,
							id -> id,
							id -> Component.literal(label(StarlightConfig.get().level(id), id))
						))
						.executes(StarlightCommands::selfLevel)))
				.then(Commands.literal("pvp")
					.then(Commands.literal("on").executes(context -> selfPvp(context, true)))
					.then(Commands.literal("off").executes(context -> selfPvp(context, false)))
					.then(playerArgument()
						.requires(op("command/prank_pvp_others"))
						.then(Commands.literal("on").executes(context -> adminPvp(context, true)))
						.then(Commands.literal("off").executes(context -> adminPvp(context, false)))))
				.then(Commands.literal("set")
					.requires(op("command/prank_set"))
					.then(playerArgument()
						.then(Commands.argument("nivel", StringArgumentType.word())
							.suggests((context, builder) -> SharedSuggestionProvider.suggest(
								StarlightConfig.get().levels.keySet(),
								builder,
								id -> id,
								id -> Component.literal(label(StarlightConfig.get().level(id), id))
							))
							.executes(context -> setLevel(context, false))
							.then(Commands.literal("reiniciar").executes(context -> setLevel(context, true))))))
				.then(Commands.literal("unlock")
					.requires(op("command/prank_unlock"))
					.then(playerArgument().executes(StarlightCommands::unlockLevel)))
				.then(Commands.literal("get")
					.requires(op("command/prank_get"))
					.then(playerArgument()
						.executes(StarlightCommands::getLevel)))
				.then(Commands.literal("list")
					.requires(op("command/prank_list"))
					.executes(StarlightCommands::listLevels))
				.then(Commands.literal("migrar")
					.requires(op("command/prank_migrar"))
					.then(Commands.argument("de", StringArgumentType.word())
						.suggests((context, builder) -> SharedSuggestionProvider.suggest(PlayerIdentity.knownNames(context.getSource().getServer()), builder))
						.then(Commands.argument("a", StringArgumentType.word())
							.suggests((context, builder) -> SharedSuggestionProvider.suggest(PlayerIdentity.knownNames(context.getSource().getServer()), builder))
							.executes(StarlightCommands::migrateRecord))))
				.then(Commands.literal("borrar")
					.requires(op("command/prank_borrar"))
					.then(Commands.argument("jugador", StringArgumentType.word())
						.suggests((context, builder) -> SharedSuggestionProvider.suggest(PlayerIdentity.knownNames(context.getSource().getServer()), builder))
						.executes(StarlightCommands::deleteRecord))));

			dispatcher.register(Commands.literal("medalla")
				.requires(op("command/medalla"))
				.then(Commands.literal("dar")
					.then(playerArgument()
						.then(Commands.argument("medalla", StringArgumentType.word())
							.suggests((context, builder) -> SharedSuggestionProvider.suggest(
								StarlightConfig.get().medals.keySet(),
								builder,
								id -> id,
								id -> Component.literal(label(StarlightConfig.get().medal(id), id))
							))
							.executes(context -> giveMedal(context, false))
							.then(Commands.argument("duracion", StringArgumentType.word())
								.executes(context -> giveMedal(context, true))))))
				.then(Commands.literal("quitar")
					.then(playerArgument()
						.then(Commands.argument("medalla", StringArgumentType.word())
							.suggests((context, builder) -> SharedSuggestionProvider.suggest(StarlightConfig.get().medals.keySet(), builder))
							.executes(StarlightCommands::revokeMedal))))
				.then(Commands.literal("lista")
					.executes(StarlightCommands::listMedalDefinitions)
					.then(playerArgument()
						.executes(StarlightCommands::listPlayerMedals))));
		});
	}

	private static Predicate<CommandSourceStack> op(String path) {
		return PermissionPredicates.require(Identifier.fromNamespaceAndPath("starlight_core", path), PermissionLevel.GAMEMASTERS);
	}

	private static int ownLevel(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Este comando sin argumentos solo lo puede usar un jugador. Prueba /prank get <jugador>."));
			return 0;
		}
		StarlightSavedData data = StarlightSavedData.get(context.getSource().getServer());
		data.rememberName(player.getUUID(), player.getGameProfile().name());
		context.getSource().sendSuccess(() -> ownStatus(data, player.getUUID()), false);
		return 1;
	}

	private static int selfLevel(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Este comando solo lo puede usar un jugador."));
			return 0;
		}
		String levelId = StringArgumentType.getString(context, "nivel");
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		SelfLevelResult result = data.selfSetLevel(player.getUUID(), player.getGameProfile().name(), levelId, System.currentTimeMillis());
		return switch (result) {
			case UNKNOWN -> {
				context.getSource().sendFailure(Component.literal("No existe el nivel «" + levelId + "». Niveles: " + String.join(", ", StarlightConfig.get().levels.keySet()) + "."));
				yield 0;
			}
			case SAME -> {
				context.getSource().sendFailure(Component.literal("Ya tienes ese nivel de pranks."));
				yield 0;
			}
			case LOCKED -> {
				context.getSource().sendFailure(Component.literal("Podrás cambiar tu nivel de nuevo en " + DurationParser.formatRemaining(data.levelLockRemainingMillis(player.getUUID(), System.currentTimeMillis())) + "."));
				yield 0;
			}
			case OK -> {
				refresh(server, player.getUUID());
				context.getSource().sendSuccess(() -> Component.literal("Tu nivel de pranks ahora es ").append(BadgeRenderer.levelLabel(levelId)).append(". " + lockSentence(data, player.getUUID())), false);
				yield 1;
			}
		};
	}

	private static int setLevel(CommandContext<CommandSourceStack> context, boolean restartLock) throws CommandSyntaxException {
		String levelId = StringArgumentType.getString(context, "nivel");
		if (!StarlightConfig.get().levels.containsKey(levelId)) {
			context.getSource().sendFailure(Component.literal("No existe el nivel «" + levelId + "». Niveles: " + String.join(", ", StarlightConfig.get().levels.keySet()) + "."));
			return 0;
		}
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			PlayerRecords.migrateInto(server, profile.id(), profile.name());
			data.setLevel(profile.id(), profile.name(), levelId, restartLock);
			refresh(server, profile.id());
			count++;
			String extra = restartLock ? " El bloqueo de autocambio empieza de nuevo." : "";
			context.getSource().sendSuccess(() -> Component.literal("Nivel de pranks de " + profile.name() + " actualizado a ").append(BadgeRenderer.levelLabel(levelId)).append("." + extra), true);
		}
		return count;
	}

	private static int unlockLevel(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			data.clearLevelLock(profile.id());
			count++;
			context.getSource().sendSuccess(() -> Component.literal(profile.name() + " ya puede cambiar su nivel de pranks."), true);
		}
		return count;
	}

	private static int selfPvp(CommandContext<CommandSourceStack> context, boolean enabled) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Este comando solo lo puede usar un jugador. Un operador puede usar /prank pvp <jugador> on|off."));
			return 0;
		}
		return applyPvp(context, player.getUUID(), player.getGameProfile().name(), enabled, false);
	}

	private static int adminPvp(CommandContext<CommandSourceStack> context, boolean enabled) throws CommandSyntaxException {
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			count += applyPvp(context, profile.id(), profile.name(), enabled, true);
		}
		return count;
	}

	private static int applyPvp(CommandContext<CommandSourceStack> context, UUID id, String name, boolean enabled, boolean bypass) {
		MinecraftServer server = context.getSource().getServer();
		PvpToggle.Result result = PvpToggle.trySet(server, id, name, enabled, bypass);
		return switch (result) {
			case NEEDS_LEVEL -> {
				context.getSource().sendFailure(Component.literal(name + " necesita un nivel de pranks primero. Sin pranks no puede llevar +."));
				yield 0;
			}
			case COOLDOWN -> {
				context.getSource().sendFailure(Component.literal("Espera " + DurationParser.formatRemaining(PvpToggle.cooldownRemainingMillis(id)) + " para volver a cambiar tu PvP."));
				yield 0;
			}
			case COMBAT -> {
				context.getSource().sendFailure(Component.literal("No puedes quitar el + durante un combate. Espera " + DurationParser.formatRemaining(dev.isnom.starlight.pvp.PvpGuard.combatRemainingMillis(id)) + "."));
				yield 0;
			}
			case OK -> {
				refresh(server, id);
				String state = enabled ? "activado" : "desactivado";
				context.getSource().sendSuccess(() -> Component.literal("PvP + de " + name + ": " + state + "."), true);
				yield 1;
			}
		};
	}

	private static int getLevel(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		StarlightSavedData data = StarlightSavedData.get(context.getSource().getServer());
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			data.rememberName(profile.id(), profile.name());
			String level = data.level(profile.id());
			context.getSource().sendSuccess(() -> Component.literal(profile.name() + ": ").append(describe(data, profile.id(), level)), false);
			count++;
		}
		return count;
	}

	private static int listLevels(CommandContext<CommandSourceStack> context) {
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		List<UUID> ids = new ArrayList<>(data.players().keySet());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!ids.contains(player.getUUID())) {
				ids.add(player.getUUID());
			}
		}
		if (ids.isEmpty()) {
			context.getSource().sendSuccess(() -> Component.literal("Nadie tiene un nivel de pranks guardado. El nivel por defecto es Sin pranks."), false);
			return 1;
		}
		ids.sort(Comparator.comparing(id -> nameOf(data, server, id), String.CASE_INSENSITIVE_ORDER));
		context.getSource().sendSuccess(() -> Component.literal("Niveles de prank (" + ids.size() + "):"), false);
		for (UUID id : ids) {
			String name = nameOf(data, server, id);
			String level = data.level(id);
			String note = lookalikeNote(server, data, id, name);
			context.getSource().sendSuccess(() -> Component.literal("- " + name + note + ": ").append(describe(data, id, level)), false);
		}
		return ids.size();
	}

	private static String lookalikeNote(MinecraftServer server, StarlightSavedData data, UUID id, String name) {
		List<String> likes = new ArrayList<>();
		for (Map.Entry<UUID, StoredPlayer> entry : data.players().entrySet()) {
			if (id.equals(entry.getKey()) || entry.getValue().name == null) {
				continue;
			}
			if (PlayerIdentity.looksAlike(name, entry.getValue().name) || name.equalsIgnoreCase(entry.getValue().name)) {
				likes.add(entry.getValue().name);
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			String online = player.getGameProfile().name();
			if (online != null && !id.equals(player.getUUID()) && PlayerIdentity.looksAlike(name, online)) {
				if (likes.stream().noneMatch(existing -> existing.equalsIgnoreCase(online))) {
					likes.add(online);
				}
			}
		}
		if (likes.isEmpty()) {
			return "";
		}
		String mark = PlayerIdentity.distinction(name);
		String extra = mark.isBlank() ? "" : " [" + mark + "]";
		return extra + " · se parece a " + String.join(", ", likes);
	}

	private static int migrateRecord(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		NameAndId from = storedProfile(context, "de");
		NameAndId to = storedProfile(context, "a");
		if (from.id().equals(to.id())) {
			context.getSource().sendFailure(Component.literal("El origen y el destino son el mismo jugador."));
			return 0;
		}
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		if (data.players().get(from.id()) == null) {
			context.getSource().sendFailure(Component.literal(from.name() + " no tiene datos que migrar."));
			return 0;
		}
		if (!data.absorb(to.id(), from.id(), to.name())) {
			context.getSource().sendFailure(Component.literal("No se pudo migrar " + from.name() + "."));
			return 0;
		}
		PlayerRecords.refresh(server, to.id());
		context.getSource().sendSuccess(() -> Component.literal("Datos de " + from.name() + " pasados a " + to.name() + ". El registro viejo se borró."), true);
		return 1;
	}

	private static int deleteRecord(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		NameAndId profile = storedProfile(context, "jugador");
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		if (!data.remove(profile.id())) {
			context.getSource().sendFailure(Component.literal(profile.name() + " no tiene un registro guardado."));
			return 0;
		}
		PlayerRecords.refresh(server, profile.id());
		context.getSource().sendSuccess(() -> Component.literal("Registro de " + profile.name() + " borrado."), true);
		return 1;
	}

	private static int giveMedal(CommandContext<CommandSourceStack> context, boolean timed) throws CommandSyntaxException {
		String medalId = StringArgumentType.getString(context, "medalla");
		MedalEntry medal = StarlightConfig.get().medal(medalId);
		if (medal == null) {
			context.getSource().sendFailure(Component.literal("No existe la medalla «" + medalId + "»."));
			return 0;
		}
		Long expiresAt = null;
		String durationLabel = "permanente";
		if (timed) {
			String raw = StringArgumentType.getString(context, "duracion");
			OptionalLong parsed = DurationParser.parseMillis(raw);
			if (parsed.isEmpty()) {
				context.getSource().sendFailure(Component.literal("Duración no válida. Usa 7d, 12h, 30m, 45s o una combinación como 1d12h."));
				return 0;
			}
			expiresAt = System.currentTimeMillis() + parsed.getAsLong();
			durationLabel = DurationParser.formatRemaining(parsed.getAsLong());
		}
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		Long expiry = expiresAt;
		String duration = durationLabel;
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			boolean created = data.grantMedal(profile.id(), profile.name(), medalId, expiry == null ? java.util.Optional.empty() : java.util.Optional.of(expiry));
			refresh(server, profile.id());
			count++;
			context.getSource().sendSuccess(() -> {
				MutableComponent message = Component.literal((created ? "Medalla concedida a " : "Medalla actualizada para ") + profile.name() + ": ")
					.append(BadgeRenderer.icon(medal.icon, medal.name, StarlightConfig.color(medal.color, 0xFFFFFF), medal.bold, medal.description))
					.append(Component.literal(" " + medal.name + ". "));
				if (expiry == null) {
					message.append("Permanente.");
				} else {
					message.append("Caduca en " + duration + ".");
				}
				return message;
			}, true);
		}
		return count;
	}

	private static int revokeMedal(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String medalId = StringArgumentType.getString(context, "medalla");
		if (!StarlightConfig.get().medals.containsKey(medalId)) {
			context.getSource().sendFailure(Component.literal("No existe la medalla «" + medalId + "»."));
			return 0;
		}
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData data = StarlightSavedData.get(server);
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			if (!data.revokeMedal(profile.id(), medalId)) {
				context.getSource().sendFailure(Component.literal(profile.name() + " no tiene la medalla «" + medalId + "»."));
				continue;
			}
			refresh(server, profile.id());
			count++;
			String name = medalName(medalId);
			context.getSource().sendSuccess(() -> Component.literal("Medalla " + name + " retirada de " + profile.name() + "."), true);
		}
		return count;
	}

	private static int listMedalDefinitions(CommandContext<CommandSourceStack> context) {
		if (StarlightConfig.get().medals.isEmpty()) {
			context.getSource().sendSuccess(() -> Component.literal("No hay medallas en la configuración."), false);
			return 1;
		}
		context.getSource().sendSuccess(() -> Component.literal("Medallas disponibles:"), false);
		StarlightConfig.get().medals.forEach((id, medal) -> context.getSource().sendSuccess(() -> Component.literal("- " + id + " ")
			.append(BadgeRenderer.icon(medal.icon, medal.name, StarlightConfig.color(medal.color, 0xFFFFFF), medal.bold, medal.description))
			.append(Component.literal(" " + medal.name + (medal.bold ? " (icono en negrita)" : ""))), false));
		return StarlightConfig.get().medals.size();
	}

	private static int listPlayerMedals(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		StarlightSavedData data = StarlightSavedData.get(context.getSource().getServer());
		long now = System.currentTimeMillis();
		int count = 0;
		for (NameAndId profile : profiles(context)) {
			data.rememberName(profile.id(), profile.name());
			StoredPlayer stored = data.players().get(profile.id());
			List<MedalGrant> medals = stored == null ? List.of() : stored.medals.stream().filter(medal -> !medal.expired(now)).toList();
			if (medals.isEmpty()) {
				context.getSource().sendSuccess(() -> Component.literal(profile.name() + " no tiene medallas."), false);
			} else {
				context.getSource().sendSuccess(() -> Component.literal("Medallas de " + profile.name() + ":"), false);
				for (MedalGrant grant : medals) {
					context.getSource().sendSuccess(() -> medalLine(grant, now), false);
				}
			}
			count++;
		}
		return count;
	}

	private static Component describe(StarlightSavedData data, UUID id, String level) {
		MutableComponent line = BadgeRenderer.levelLabel(level);
		line.append(Component.literal(data.pvpPlus(id) ? ". PvP +: activado." : ". PvP +: desactivado."));
		long now = System.currentTimeMillis();
		StoredPlayer stored = data.players().get(id);
		if (stored != null) {
			List<MedalGrant> medals = stored.medals.stream().filter(medal -> !medal.expired(now)).toList();
			if (!medals.isEmpty()) {
				line.append(Component.literal(". Medallas: "));
				boolean first = true;
				for (MedalGrant grant : medals) {
					if (!first) {
						line.append(Component.literal(", "));
					}
					first = false;
					line.append(medalLine(grant, now));
				}
			}
		}
		return line;
	}

	private static Component ownStatus(StarlightSavedData data, UUID id) {
		MutableComponent line = Component.literal("Tu nivel de pranks es ").append(describe(data, id, data.level(id)));
		line.append(Component.literal(" " + lockSentence(data, id)));
		return line;
	}

	private static String lockSentence(StarlightSavedData data, UUID id) {
		long remaining = data.levelLockRemainingMillis(id, System.currentTimeMillis());
		if (remaining <= 0L) {
			return "Puedes cambiar tu nivel ahora.";
		}
		return "Podrás cambiar tu nivel de nuevo en " + DurationParser.formatRemaining(remaining) + ".";
	}

	private static Component medalLine(MedalGrant grant, long now) {
		MedalEntry medal = StarlightConfig.get().medal(grant.id());
		String name = medal == null ? grant.id() : medal.name;
		MutableComponent line = medal == null
			? Component.literal(name)
			: BadgeRenderer.icon(medal.icon, medal.name, StarlightConfig.color(medal.color, 0xFFFFFF), medal.bold, medal.description)
				.append(Component.literal(" " + name));
		if (grant.permanent()) {
			line.append(Component.literal(" (permanente)"));
		} else {
			long left = grant.expiresAt().orElse(now) - now;
			line.append(Component.literal(" (caduca en " + DurationParser.formatRemaining(left) + ")"));
		}
		return line;
	}

	private static void refresh(MinecraftServer server, UUID id) {
		ServerPlayer player = server.getPlayerList().getPlayer(id);
		if (player != null) {
			DisplayTeams.refresh(player);
		}
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> playerArgument() {
		return Commands.argument("jugador", StringArgumentType.word())
			.suggests((context, builder) -> SharedSuggestionProvider.suggest(PlayerIdentity.knownNames(context.getSource().getServer()), builder));
	}

	private static List<NameAndId> profiles(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String name = StringArgumentType.getString(context, "jugador");
		Optional<NameAndId> resolved = PlayerIdentity.resolveKnown(context.getSource().getServer(), name);
		if (resolved.isEmpty()) {
			throw new SimpleCommandExceptionType(Component.literal(PlayerIdentity.unknownMessage(context.getSource().getServer(), name))).create();
		}
		return new ArrayList<>(List.of(resolved.get()));
	}

	private static NameAndId storedProfile(CommandContext<CommandSourceStack> context, String argument) throws CommandSyntaxException {
		String name = StringArgumentType.getString(context, argument);
		Optional<NameAndId> resolved = PlayerIdentity.resolveStored(context.getSource().getServer(), name);
		if (resolved.isEmpty()) {
			throw new SimpleCommandExceptionType(Component.literal(PlayerIdentity.unknownMessage(context.getSource().getServer(), name))).create();
		}
		return resolved.get();
	}

	private static String nameOf(StarlightSavedData data, MinecraftServer server, UUID id) {
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		if (online != null) {
			return online.getGameProfile().name();
		}
		StoredPlayer stored = data.players().get(id);
		if (stored != null && stored.name != null && !stored.name.isBlank()) {
			return stored.name;
		}
		return id.toString();
	}

	private static String medalName(String id) {
		MedalEntry medal = StarlightConfig.get().medal(id);
		return medal == null ? id : medal.name;
	}

	private static String label(LevelEntry entry, String id) {
		return entry == null || entry.name == null ? id : entry.name;
	}

	private static String label(MedalEntry entry, String id) {
		return entry == null || entry.name == null ? id : entry.name;
	}
}
