package dev.isnom.starlight.command;

import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.identity.PlayerIdentity;
import dev.isnom.starlight.rank.Ranks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;

import java.util.Optional;

public final class RankCommands {
	private RankCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(Commands.literal("rango")
			.executes(RankCommands::viewSelf)
			.then(Commands.literal("ver")
				.executes(RankCommands::viewSelf)
				.then(playerArgument().executes(RankCommands::viewOther)))
			.then(Commands.literal("set")
				.requires(rankManagers())
				.then(playerArgument()
					.then(Commands.argument("rango", StringArgument.word())
						.suggests(CommandSuggestions.ranks())
						.executes(RankCommands::set))))
			.then(Commands.literal("quitar")
				.requires(rankManagers())
				.then(playerArgument().executes(RankCommands::clear)))));
	}

	private static int viewSelf(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Indica un jugador: /rango ver <jugador>."));
			return 0;
		}
		return report(context, new NameAndId(player.getUUID(), player.getGameProfile().name()));
	}

	private static int viewOther(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		return report(context, resolve(context));
	}

	private static int report(CommandContext<CommandSourceStack> context, NameAndId profile) {
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData.get(server).rememberName(profile.id(), profile.name());
		String rankId = Ranks.effectiveId(server, profile.id(), profile.name());
		boolean assigned = Ranks.assigned(server, profile.id());
		String how = assigned ? "asignado" : "automático";
		context.getSource().sendSuccess(() -> Component.literal(profile.name() + ": ").append(Ranks.label(StarlightConfig.get().rank(rankId))).append(" (" + rankId + ", " + how + ")."), false);
		return 1;
	}

	private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String rankId = StringArgument.getString(context, "rango");
		if (StarlightConfig.get().rank(rankId) == null) {
			context.getSource().sendFailure(Component.literal("No existe el rango «" + rankId + "». Rangos: " + String.join(", ", StarlightConfig.get().ranks().entries.keySet()) + "."));
			return 0;
		}
		NameAndId profile = resolve(context);
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData.get(server).setExplicitRank(profile.id(), profile.name(), rankId);
		refresh(server, profile.id());
		context.getSource().sendSuccess(() -> Component.literal("Rango de " + profile.name() + ": ").append(Ranks.label(StarlightConfig.get().rank(rankId))).append("."), true);
		return 1;
	}

	private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		NameAndId profile = resolve(context);
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData.get(server).setExplicitRank(profile.id(), profile.name(), null);
		refresh(server, profile.id());
		String rankId = Ranks.effectiveId(server, profile.id(), profile.name());
		context.getSource().sendSuccess(() -> Component.literal(profile.name() + " vuelve al rango automático: ").append(Ranks.label(StarlightConfig.get().rank(rankId))).append("."), true);
		return 1;
	}

	private static void refresh(MinecraftServer server, java.util.UUID id) {
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		if (online != null) {
			DisplayTeams.refresh(online);
			return;
		}
		String name = Ranks.nameOf(server, id);
		if (!name.isBlank()) {
			DisplayTeams.sync(server, id, name);
		}
	}

	private static java.util.function.Predicate<CommandSourceStack> rankManagers() {
		return PermissionPredicates.custom(context -> {
			if (context.permissionLevel().isEqualOrHigherThan(PermissionLevel.byId(StarlightConfig.get().ranks().opLevel()))) {
				return true;
			}
			CommandSourceStack source = context.orElse(PermissionContext.COMMAND_SOURCE_STACK, null);
			if (source == null) {
				return false;
			}
			ServerPlayer player = source.getPlayer();
			if (player == null) {
				return false;
			}
			return "admin".equals(Ranks.effectiveId(source.getServer(), player.getUUID(), player.getGameProfile().name()));
		}, false);
	}

	private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> playerArgument() {
		return Commands.argument("jugador", StringArgument.word())
			.suggests(CommandSuggestions.knownNames());
	}

	private static NameAndId resolve(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String name = StringArgument.getString(context, "jugador");
		Optional<NameAndId> resolved = PlayerIdentity.resolveKnown(context.getSource().getServer(), name);
		if (resolved.isEmpty()) {
			throw new SimpleCommandExceptionType(Component.literal(PlayerIdentity.unknownMessage(context.getSource().getServer(), name))).create();
		}
		return resolved.get();
	}
}
