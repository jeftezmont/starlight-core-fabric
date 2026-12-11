package dev.isnom.starlight.command;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.identity.PlayerIdentity;
import dev.isnom.starlight.profile.MedalDisplay;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class CommandSuggestions {
	private CommandSuggestions() {
	}

	public static SuggestionProvider<CommandSourceStack> knownNames() {
		return SuggestionProviders.serverOnly((server, context, builder) ->
			SuggestionContext.suggest(PlayerIdentity.knownNames(server), builder));
	}

	public static SuggestionProvider<CommandSourceStack> levels() {
		return SuggestionProviders.serverOnly((server, context, builder) ->
			SuggestionContext.suggest(
				StarlightConfig.get().levels.keySet(),
				builder,
				id -> id,
				id -> Component.literal(label(StarlightConfig.get().level(id) == null ? null : StarlightConfig.get().level(id).name, id))
			));
	}

	public static SuggestionProvider<CommandSourceStack> medals() {
		return SuggestionProviders.serverOnly((server, context, builder) ->
			SuggestionContext.suggest(
				StarlightConfig.get().medals.keySet(),
				builder,
				id -> id,
				id -> Component.literal(label(StarlightConfig.get().medal(id) == null ? null : StarlightConfig.get().medal(id).name, id))
			));
	}

	public static SuggestionProvider<CommandSourceStack> medalIds() {
		return SuggestionProviders.serverOnly((server, context, builder) ->
			SuggestionContext.suggest(StarlightConfig.get().medals.keySet(), builder));
	}

	public static SuggestionProvider<CommandSourceStack> ranks() {
		return SuggestionProviders.serverOnly((server, context, builder) ->
			SuggestionContext.suggest(StarlightConfig.get().ranks().entries.keySet(), builder));
	}

	public static SuggestionProvider<CommandSourceStack> ownedMedals() {
		return SuggestionProviders.serverOnly((server, context, builder) -> {
			if (!(context.getSource().entity() instanceof ServerPlayer player)) {
				return builder.buildFuture();
			}
			StoredPlayer stored = StarlightSavedData.get(server).players().get(player.getUUID());
			List<String> ids = MedalDisplay.owned(stored, System.currentTimeMillis()).stream().map(MedalGrant::id).toList();
			return SuggestionContext.suggest(ids, builder);
		});
	}

	private static String label(String name, String id) {
		return name == null || name.isBlank() ? id : name;
	}
}
