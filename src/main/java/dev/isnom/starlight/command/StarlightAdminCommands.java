package dev.isnom.starlight.command;

import com.mojang.brigadier.context.CommandContext;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.display.DisplayTeams;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

public final class StarlightAdminCommands {
	private static final long CONFIRM_WINDOW_MILLIS = 30_000L;
	private static final Map<String, Long> PENDING_WIPE = new HashMap<>();

	private StarlightAdminCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(Commands.literal("starlight")
			.requires(PermissionPredicates.custom(
				context -> context.permissionLevel().isEqualOrHigherThan(PermissionLevel.byId(StarlightConfig.get().ranks().opLevel())),
				false
			))
			.then(Commands.literal("equipos")
				.then(Commands.literal("limpiar")
					.executes(StarlightAdminCommands::clearManaged)
					.then(Commands.literal("todos")
						.executes(StarlightAdminCommands::askWipe)
						.then(Commands.literal("confirmar").executes(StarlightAdminCommands::confirmWipe)))))));
	}

	private static int clearManaged(CommandContext<CommandSourceStack> context) {
		int removed = DisplayTeams.clearManaged(context.getSource().getServer());
		context.getSource().sendSuccess(() -> Component.literal("Se quitaron " + removed + " equipos de Starlight y se rehicieron los de quien está conectado."), true);
		return removed;
	}

	private static int askWipe(CommandContext<CommandSourceStack> context) {
		PENDING_WIPE.put(key(context.getSource()), System.currentTimeMillis());
		context.getSource().sendSuccess(() -> Component.literal("Esto borra TODOS los equipos del servidor, también los que no son de Starlight. Confirma en 30 segundos con /starlight equipos limpiar todos confirmar."), false);
		return 1;
	}

	private static int confirmWipe(CommandContext<CommandSourceStack> context) {
		String id = key(context.getSource());
		Long asked = PENDING_WIPE.remove(id);
		if (asked == null || System.currentTimeMillis() - asked > CONFIRM_WINDOW_MILLIS) {
			context.getSource().sendFailure(Component.literal("No hay una confirmación pendiente. Vuelve a ejecutar /starlight equipos limpiar todos y confírmalo en 30 segundos."));
			return 0;
		}
		int removed = DisplayTeams.clearAll(context.getSource().getServer());
		context.getSource().sendSuccess(() -> Component.literal("Se borraron " + removed + " equipos. Los de Starlight se vuelven a crear para quien está conectado."), true);
		return removed;
	}

	private static String key(CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		return player == null ? "console" : player.getUUID().toString();
	}
}
