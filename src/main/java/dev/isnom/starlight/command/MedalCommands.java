package dev.isnom.starlight.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.isnom.starlight.config.MedalEntry;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.display.DisplayTeams;
import dev.isnom.starlight.profile.MedalDisplay;
import dev.isnom.starlight.text.BadgeRenderer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public final class MedalCommands {
	private MedalCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(Commands.literal("medallas")
			.executes(MedalCommands::list)
			.then(Commands.literal("mostrar")
				.then(Commands.argument("medalla", StringArgumentType.word())
					.suggests(ownedMedals())
					.executes(context -> show(context, false))
					.then(Commands.argument("posicion", IntegerArgumentType.integer(1))
						.executes(context -> show(context, true)))))
			.then(Commands.literal("ocultar")
				.then(Commands.argument("medalla", StringArgumentType.word())
					.suggests(ownedMedals())
					.executes(MedalCommands::hide)))
			.then(Commands.literal("orden")
				.then(Commands.argument("m1", StringArgumentType.word())
					.suggests(ownedMedals())
					.executes(context -> order(context, 1))
					.then(Commands.argument("m2", StringArgumentType.word())
						.suggests(ownedMedals())
						.executes(context -> order(context, 2))
						.then(Commands.argument("m3", StringArgumentType.word())
							.suggests(ownedMedals())
							.executes(context -> order(context, 3))))))
			.then(Commands.literal("ocultar-todas").executes(MedalCommands::hideAll))
			.then(Commands.literal("mostrar-todas").executes(MedalCommands::showAll))));
	}

	public static SuggestionProvider<CommandSourceStack> ownedMedals() {
		return (context, builder) -> {
			ServerPlayer player = context.getSource().getPlayer();
			if (player == null) {
				return builder.buildFuture();
			}
			StoredPlayer stored = StarlightSavedData.get(context.getSource().getServer()).players().get(player.getUUID());
			List<String> ids = MedalDisplay.owned(stored, System.currentTimeMillis()).stream().map(MedalGrant::id).toList();
			return SharedSuggestionProvider.suggest(ids, builder);
		};
	}

	public static List<Component> describe(StoredPlayer stored, long now) {
		List<Component> lines = new ArrayList<>();
		int max = StarlightConfig.get().maxVisibleMedals();
		List<MedalGrant> owned = MedalDisplay.owned(stored, now);
		List<MedalGrant> visible = MedalDisplay.visible(stored, now);
		if (owned.isEmpty()) {
			lines.add(Component.literal("No tienes medallas."));
			return lines;
		}
		lines.add(Component.literal("Tus medallas. Visibles: " + visible.size() + "/" + max + "."));
		for (MedalGrant grant : visible) {
			int position = visible.indexOf(grant) + 1;
			lines.add(Component.literal(position + ". ").append(medalLabel(grant)));
		}
		for (MedalGrant grant : owned) {
			if (visible.stream().anyMatch(shown -> shown.id().equals(grant.id()))) {
				continue;
			}
			lines.add(Component.literal("oculta: ").append(medalLabel(grant)));
		}
		boolean hidden = stored != null && stored.hideAllMedals;
		lines.add(Component.literal(hidden ? "Ocultar todas: sí." : "Ocultar todas: no."));
		return lines;
	}

	private static int list(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		StoredPlayer stored = StarlightSavedData.get(context.getSource().getServer()).players().get(player.getUUID());
		for (Component line : describe(stored, System.currentTimeMillis())) {
			context.getSource().sendSuccess(() -> line, false);
		}
		return 1;
	}

	private static int show(CommandContext<CommandSourceStack> context, boolean positioned) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		String medalId = StringArgumentType.getString(context, "medalla");
		Integer position = positioned ? IntegerArgumentType.getInteger(context, "posicion") : null;
		StoredPlayer stored = StarlightSavedData.get(context.getSource().getServer()).getOrCreate(player.getUUID());
		String error = MedalDisplay.show(stored, medalId, position, System.currentTimeMillis());
		if (error != null) {
			context.getSource().sendFailure(Component.literal(error));
			return 0;
		}
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		int slot = stored.visibleMedals.indexOf(medalId) + 1;
		context.getSource().sendSuccess(() -> Component.literal("Medalla " + name(medalId) + " visible en la posición " + slot + "."), false);
		return 1;
	}

	private static int hide(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		String medalId = StringArgumentType.getString(context, "medalla");
		StoredPlayer stored = StarlightSavedData.get(context.getSource().getServer()).getOrCreate(player.getUUID());
		String error = MedalDisplay.hide(stored, medalId, System.currentTimeMillis());
		if (error != null) {
			context.getSource().sendFailure(Component.literal(error));
			return 0;
		}
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		context.getSource().sendSuccess(() -> Component.literal("Medalla " + name(medalId) + " oculta. Sigues teniéndola."), false);
		return 1;
	}

	private static int order(CommandContext<CommandSourceStack> context, int count) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		List<String> ids = new ArrayList<>();
		ids.add(StringArgumentType.getString(context, "m1"));
		if (count > 1) {
			ids.add(StringArgumentType.getString(context, "m2"));
		}
		if (count > 2) {
			ids.add(StringArgumentType.getString(context, "m3"));
		}
		StoredPlayer stored = StarlightSavedData.get(context.getSource().getServer()).getOrCreate(player.getUUID());
		String error = MedalDisplay.order(stored, ids, System.currentTimeMillis());
		if (error != null) {
			context.getSource().sendFailure(Component.literal(error));
			return 0;
		}
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		context.getSource().sendSuccess(() -> Component.literal("Orden de medallas visibles actualizado."), false);
		return 1;
	}

	private static int hideAll(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		MedalDisplay.hideAll(StarlightSavedData.get(context.getSource().getServer()).getOrCreate(player.getUUID()));
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		context.getSource().sendSuccess(() -> Component.literal("Todas tus medallas están ocultas. Sigues teniéndolas."), false);
		return 1;
	}

	private static int showAll(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = self(context);
		if (player == null) {
			return 0;
		}
		MedalDisplay.showAll(StarlightSavedData.get(context.getSource().getServer()).getOrCreate(player.getUUID()), System.currentTimeMillis());
		StarlightSavedData.get(context.getSource().getServer()).setDirty();
		DisplayTeams.refresh(player);
		int max = StarlightConfig.get().maxVisibleMedals();
		context.getSource().sendSuccess(() -> Component.literal("Se muestran hasta " + max + " medallas, en el orden en que se concedieron."), false);
		return 1;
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

	private static Component medalLabel(MedalGrant grant) {
		MedalEntry medal = StarlightConfig.get().medal(grant.id());
		if (medal == null) {
			return Component.literal(grant.id());
		}
		MutableComponent line = BadgeRenderer.icon(medal.icon, medal.name, StarlightConfig.color(medal.color, 0xFFFFFF), medal.bold, medal.description);
		return line.append(Component.literal(" " + medal.name));
	}

	private static String name(String id) {
		MedalEntry medal = StarlightConfig.get().medal(id);
		return medal == null || medal.name == null ? id : medal.name;
	}
}
