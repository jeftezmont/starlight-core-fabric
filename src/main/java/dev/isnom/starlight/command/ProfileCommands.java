package dev.isnom.starlight.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.identity.PlayerIdentity;
import dev.isnom.starlight.profile.MedalDisplay;
import dev.isnom.starlight.profile.ProfileScreens;
import dev.isnom.starlight.profile.ProfileService;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

import java.util.List;
import java.util.Optional;

public final class ProfileCommands {
	private ProfileCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(Commands.literal("perfil")
			.executes(ProfileCommands::edit)
			.then(Commands.literal("ver")
				.executes(ProfileCommands::viewSelf)
				.then(Commands.argument("jugador", StringArgumentType.word())
					.suggests((context, builder) -> SharedSuggestionProvider.suggest(PlayerIdentity.knownNames(context.getSource().getServer()), builder))
					.executes(ProfileCommands::viewOther)))
			.then(Commands.literal("base")
				.executes(context -> spot(context, false, false))
				.then(Commands.literal("borrar").executes(context -> spot(context, false, true))))
			.then(Commands.literal("portal")
				.executes(context -> spot(context, true, false))
				.then(Commands.literal("borrar").executes(context -> spot(context, true, true))))
			.then(Commands.literal("nivel")
				.executes(context -> openLevel(context))
				.then(Commands.argument("nivel", StringArgumentType.word())
					.suggests((context, builder) -> SharedSuggestionProvider.suggest(StarlightConfig.get().levels.keySet(), builder))
					.executes(ProfileCommands::setLevel)))
			.then(Commands.literal("pvp").executes(ProfileCommands::togglePvp))
			.then(Commands.literal("medallero").executes(ProfileCommands::openMedals))
			.then(Commands.literal("medalla")
				.then(Commands.literal("mostrar")
					.then(Commands.argument("medalla", StringArgumentType.word())
						.suggests(MedalCommands.ownedMedals())
						.executes(context -> showMedal(context, false))
						.then(Commands.argument("posicion", IntegerArgumentType.integer(1))
							.executes(context -> showMedal(context, true)))))
				.then(Commands.literal("ocultar")
					.then(Commands.argument("medalla", StringArgumentType.word())
						.suggests(MedalCommands.ownedMedals())
						.executes(ProfileCommands::hideMedal)))
				.then(Commands.literal("alternar")
					.then(Commands.argument("medalla", StringArgumentType.word())
						.suggests(MedalCommands.ownedMedals())
						.executes(ProfileCommands::toggleMedal)))
				.then(Commands.literal("subir")
					.then(Commands.argument("medalla", StringArgumentType.word())
						.suggests(MedalCommands.ownedMedals())
						.executes(context -> moveMedal(context, -1))))
				.then(Commands.literal("bajar")
					.then(Commands.argument("medalla", StringArgumentType.word())
						.suggests(MedalCommands.ownedMedals())
						.executes(context -> moveMedal(context, 1)))))
			.then(Commands.literal("ocultar-todas").executes(context -> hideAll(context)))
			.then(Commands.literal("mostrar-todas").executes(context -> showAll(context)))));
	}

	private static int edit(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		ProfileScreens.openEditor(player);
		return 1;
	}

	private static int viewSelf(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Indica un jugador: /perfil ver <nick>."));
			return 0;
		}
		return view(context, new NameAndId(player.getUUID(), player.getGameProfile().name()));
	}

	private static int viewOther(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String name = StringArgumentType.getString(context, "jugador");
		Optional<NameAndId> resolved = PlayerIdentity.resolveStored(context.getSource().getServer(), name);
		if (resolved.isEmpty()) {
			context.getSource().sendFailure(Component.literal("No se encontró al jugador «" + name + "». Tiene que haber entrado al menos una vez; no se consulta a Mojang."));
			return 0;
		}
		return view(context, resolved.get());
	}

	private static int view(CommandContext<CommandSourceStack> context, NameAndId target) {
		MinecraftServer server = context.getSource().getServer();
		StarlightSavedData.get(server).rememberName(target.id(), target.name());
		boolean op = ProfileService.isOp(context.getSource());
		ServerPlayer viewer = context.getSource().getPlayer();
		if (viewer == null) {
			ProfileService.sendLines(context.getSource(), ProfileService.viewLines(server, target.id(), target.name(), op));
			return 1;
		}
		ProfileScreens.openView(viewer, target.id(), target.name(), op);
		return 1;
	}

	private static int spot(CommandContext<CommandSourceStack> context, boolean portal, boolean clear) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		if (portal && clear) {
			ProfileService.clearPortal(player);
		} else if (portal) {
			ProfileService.markPortal(player);
		} else if (clear) {
			ProfileService.clearBase(player);
		} else {
			ProfileService.markBase(player);
		}
		ProfileScreens.openEditor(player);
		return 1;
	}

	private static int openLevel(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		ProfileScreens.openLevel(player);
		return 1;
	}

	private static int setLevel(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		ProfileService.Notice notice = ProfileService.setOwnLevel(player, StringArgumentType.getString(context, "nivel"));
		if (notice.ok()) {
			context.getSource().sendSuccess(() -> notice.message(), false);
		} else {
			context.getSource().sendFailure(notice.message());
		}
		ProfileScreens.openLevel(player);
		return notice.ok() ? 1 : 0;
	}

	private static int togglePvp(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		ProfileService.Notice notice = ProfileService.toggleOwnPvp(player);
		if (notice.ok()) {
			context.getSource().sendSuccess(() -> notice.message(), false);
		} else {
			context.getSource().sendFailure(notice.message());
		}
		ProfileScreens.openLevel(player);
		return notice.ok() ? 1 : 0;
	}

	private static int openMedals(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static int showMedal(CommandContext<CommandSourceStack> context, boolean positioned) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		String medalId = StringArgumentType.getString(context, "medalla");
		Integer position = positioned ? IntegerArgumentType.getInteger(context, "posicion") : null;
		return mutate(context, player, MedalDisplay.show(stored(context, player), medalId, position, System.currentTimeMillis()), true);
	}

	private static int toggleMedal(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		String medalId = StringArgumentType.getString(context, "medalla");
		long now = System.currentTimeMillis();
		StoredPlayer stored = stored(context, player);
		boolean shown = MedalDisplay.visible(stored, now).stream().anyMatch(grant -> grant.id().equals(medalId));
		if (shown) {
			String error = MedalDisplay.hide(stored, medalId, now);
			if (error != null) {
				context.getSource().sendFailure(Component.literal(error));
				ProfileScreens.openMedals(player);
				return 0;
			}
		} else {
			String error = MedalDisplay.show(stored, medalId, null, now);
			if (error != null) {
				if (MedalDisplay.visible(stored, now).size() >= StarlightConfig.get().maxVisibleMedals()) {
					player.sendSystemMessage(MedalDisplay.fullMessage());
				} else {
					context.getSource().sendFailure(Component.literal(error));
				}
				ProfileScreens.openMedals(player);
				return 0;
			}
		}
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static int moveMedal(CommandContext<CommandSourceStack> context, int delta) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		String medalId = StringArgumentType.getString(context, "medalla");
		long now = System.currentTimeMillis();
		StoredPlayer stored = stored(context, player);
		List<MedalGrant> visible = MedalDisplay.visible(stored, now);
		int index = -1;
		for (int i = 0; i < visible.size(); i++) {
			if (visible.get(i).id().equals(medalId)) {
				index = i;
				break;
			}
		}
		int target = index + delta;
		if (index >= 0 && target >= 0 && target < visible.size()) {
			MedalDisplay.move(stored, medalId, delta, now);
			StarlightSavedData.get(context.getSource().getServer()).setDirty();
			DisplayTeams.refresh(player);
		}
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static int hideMedal(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		String medalId = StringArgumentType.getString(context, "medalla");
		String error = MedalDisplay.hide(stored(context, player), medalId, System.currentTimeMillis());
		if (error != null) {
			context.getSource().sendFailure(Component.literal(error));
			ProfileScreens.openMedals(player);
			return 0;
		}
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		context.getSource().sendSuccess(() -> Component.literal("Medalla " + medalName(medalId) + " oculta. Sigues teniéndola."), false);
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static int hideAll(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		MedalDisplay.hideAll(stored(context, player));
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		context.getSource().sendSuccess(() -> Component.literal("Todas tus medallas están ocultas. Sigues teniéndolas."), false);
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static int showAll(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		MedalDisplay.showAll(stored(context, player), System.currentTimeMillis());
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		int max = StarlightConfig.get().maxVisibleMedals();
		context.getSource().sendSuccess(() -> Component.literal("Se muestran hasta " + max + " medallas, en el orden en que se concedieron."), false);
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static int mutate(CommandContext<CommandSourceStack> context, ServerPlayer player, String error, boolean reopenMedals) {
		if (error != null) {
			context.getSource().sendFailure(Component.literal(error));
			if (reopenMedals) {
				ProfileScreens.openMedals(player);
			}
			return 0;
		}
		StarlightSavedData data = StarlightSavedData.get(context.getSource().getServer());
		data.setDirty();
		DisplayTeams.refresh(player);
		String medalId = StringArgumentType.getString(context, "medalla");
		StoredPlayer stored = data.players().get(player.getUUID());
		int position = stored == null ? 0 : stored.visibleMedals.indexOf(medalId) + 1;
		context.getSource().sendSuccess(() -> Component.literal("Medalla " + medalName(medalId) + " visible en la posición " + position + "."), false);
		ProfileScreens.openMedals(player);
		return 1;
	}

	private static StoredPlayer stored(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		return StarlightSavedData.get(context.getSource().getServer()).getOrCreate(player.getUUID());
	}

	private static ServerPlayer self(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Este comando solo lo puede usar un jugador."));
			return null;
		}
		StarlightSavedData.get(context.getSource().getServer()).rememberName(player.getUUID(), player.getGameProfile().name());
		return player;
	}

	private static String medalName(String id) {
		var medal = StarlightConfig.get().medal(id);
		return medal == null || medal.name == null ? id : medal.name;
	}
}
