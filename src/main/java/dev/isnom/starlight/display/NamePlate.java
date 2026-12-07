package dev.isnom.starlight.display;

import dev.isnom.starlight.data.StarlightSavedData;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.profile.MedalDisplay;
import dev.isnom.starlight.rank.Ranks;
import dev.isnom.starlight.text.BadgeRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

public final class NamePlate {
	private NamePlate() {
	}

	public static MutableComponent line(MinecraftServer server, UUID id, String name) {
		MutableComponent row = Component.empty();
		row.append(Ranks.label(Ranks.effective(server, id, name)));
		row.append(Component.literal(" "));
		row.append(Component.literal(name == null ? "" : name));
		row.append(suffix(server, id));
		return row;
	}

	public static MutableComponent prefix(MinecraftServer server, UUID id, String name) {
		MutableComponent prefix = Component.empty();
		prefix.append(Ranks.label(Ranks.effective(server, id, name)));
		prefix.append(Component.literal(" "));
		return prefix;
	}

	public static Component suffix(MinecraftServer server, UUID id) {
		StarlightSavedData data = StarlightSavedData.get(server);
		StoredPlayer stored = data.players().get(id);
		return DisplayTeams.composeSuffix(
			BadgeRenderer.badges(data.level(id), data.pvpPlus(id), MedalDisplay.visible(stored, System.currentTimeMillis())),
			Component.empty()
		);
	}
}
