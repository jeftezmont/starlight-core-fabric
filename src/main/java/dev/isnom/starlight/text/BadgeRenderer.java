package dev.isnom.starlight.text;

import com.mojang.authlib.GameProfile;
import dev.isnom.starlight.config.LevelEntry;
import dev.isnom.starlight.config.MedalEntry;
import dev.isnom.starlight.config.StarlightConfig;
import dev.isnom.starlight.data.MedalGrant;
import dev.isnom.starlight.data.StoredPlayer;
import dev.isnom.starlight.prank.PrankLevels;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.List;

public final class BadgeRenderer {
	private BadgeRenderer() {
	}

	public static Component playerHead(GameProfile profile) {
		return Component.object(new PlayerSprite(ResolvableProfile.createResolved(profile), true));
	}

	public static MutableComponent badges(String levelId, boolean pvpPlus, List<MedalGrant> medals) {
		StarlightConfig config = StarlightConfig.get();
		MutableComponent row = Component.empty();
		LevelEntry level = config.level(levelId);
		if (level == null) {
			level = config.level(PrankLevels.SIN_PRANKS);
		}
		if (level != null) {
			boolean plus = pvpPlus && levelId != null && !PrankLevels.SIN_PRANKS.equals(levelId);
			String glyph = level.icon + (plus ? "+" : "");
			String description = level.description == null ? "" : level.description;
			if (plus) {
				description = description + "\n+ PvP activado: puede matarse con otros miembros que tengan +.";
			}
			row.append(icon(glyph, level.name, StarlightConfig.color(level.color, 0xFFFFFF), false, description));
		}
		if (medals != null) {
			for (MedalGrant grant : medals) {
				MedalEntry medal = config.medal(grant.id());
				if (medal == null) {
					continue;
				}
				row.append(Component.literal(" "));
				row.append(icon(medal.icon, medal.name, StarlightConfig.color(medal.color, 0xFFFFFF), medal.bold, medal.description));
			}
		}
		return row;
	}

	public static MutableComponent badges(StoredPlayer player, long now) {
		String level = player == null || player.level == null ? PrankLevels.SIN_PRANKS : player.level;
		List<MedalGrant> medals = player == null ? List.of() : player.medals.stream().filter(medal -> !medal.expired(now)).toList();
		boolean plus = player != null && player.pvpPlus;
		return badges(level, plus, medals);
	}

	public static MutableComponent icon(String glyph, String name, int color, boolean bold, String description) {
		MutableComponent title = Component.literal(name == null ? "" : name).withStyle(style -> {
			Style next = style.withColor(color).withBold(false);
			return next;
		});
		MutableComponent hover = title.append(Component.literal("\n").withStyle(style -> style.withColor(0xFFFFFF).withBold(false)))
			.append(Component.literal(description == null ? "" : description).withStyle(style -> style.withColor(0xFFFFFF).withBold(false)));
		return Component.literal(glyph == null ? "" : glyph).withStyle(style -> {
			Style next = style.withColor(color).withHoverEvent(new HoverEvent.ShowText(hover));
			if (bold) {
				next = next.withBold(true);
			}
			return next;
		});
	}

	public static MutableComponent levelLabel(String levelId) {
		LevelEntry level = StarlightConfig.get().level(levelId);
		if (level == null) {
			return Component.literal(levelId);
		}
		int color = StarlightConfig.color(level.color, 0xFFFFFF);
		return icon(level.icon, level.name, color, false, level.description)
			.append(Component.literal(" "))
			.append(Component.literal(level.name).withStyle(style -> style.withColor(color)));
	}
}
